package com.campsite1191.cove.playback.exoplayer
import com.campsite1191.cove.util.coroutines.threadFactory
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock


/**
 * Asks for the next segments of a live stream with short segments (ultra low latency: 1 s) while the player loads one.<br></br>
 * A segment the googlevideo edge hasn't cached is answered in ~1.4 s however old it is, and the player asks for one segment of a track
 * at a time, so 1 s segments came at 0.41x of real time and the stream stalled every few seconds (upstream SmartTube #6009). Requests in
 * parallel are answered in the same ~1.4 s each.<br></br>
 * Only the segments the server said exist (X-Head-Seqnum) are asked for ahead: a later one is held until it exists (hang=1).<br></br>
 * A stream that ended and isn't processed yet (post-live DVR, see #ofEndedStream) is asked for by segment number the same way, its 1 s
 * segments too: a segment was answered in ~1.1 s, and the video stalled ~5 s every 10-30 s (X4GJ6ZKvUrI, 6 h after the stream ended).
 * All its segments exist: up to its last one, as long as the server doesn't say its head.
 */
class LiveSegmentPrefetcher : DataSource.Factory {
    private val stateLock = ReentrantLock()
    private val upstreamFactory: DataSource.Factory
    private val executor: Executor

    /**
     * Of a stream that ended: its last segment, as its length says (see #getLastSeqNum). -1 for a live stream, or unknown
     */
    private val lastSeqNum: Long

    /**
     * The segments asked for ahead by their key (see SegmentId#key)
     */
    private val segments = HashMap<String, Segment>()

    private var headSeqNum = -1L
    private var keptBytes = 0L

    constructor(upstreamFactory: DataSource.Factory) : this(upstreamFactory, EXECUTOR)

    @VisibleForTesting
    constructor(upstreamFactory: DataSource.Factory, executor: Executor) : this(upstreamFactory, executor, -1)

    @VisibleForTesting
    constructor(upstreamFactory: DataSource.Factory, executor: Executor, lastSeqNum: Long) {
        this.upstreamFactory = upstreamFactory
        this.executor = executor
        this.lastSeqNum = lastSeqNum
    }

    override fun createDataSource(): DataSource = PrefetchingDataSource(upstreamFactory.createDataSource())

    /**
     * The segments asked for ahead and not read yet
     */
    @VisibleForTesting
    val pendingCount: Int get() = stateLock.withLock { segments.size }

    @VisibleForTesting
    val keptBytesValue: Long get() = stateLock.withLock { keptBytes }

    /**
     * The segment the player asks for, if asked for ahead. The older ones of its track are dropped: it went past them. So are the ones of
     * the qualities of its kind (video or audio) it left.
     */
    private fun take(id: SegmentId): Segment? = stateLock.withLock {
        val taken = segments.remove(id.key())

        if (taken != null) {
            taken.isTaken = true
            unkeep(taken)
        }

        val nowMs = clock.now()
        val iterator = segments.values.iterator()
        while (iterator.hasNext()) {
            val segment = iterator.next()
            val isSameTrack = segment.id.base == id.base
            val isPassed = isSameTrack && (segment.id.num < id.num || segment.id.num > id.num + PREFETCH_COUNT)
            val isLeftQuality = !isSameTrack && id.kind != null && id.kind == segment.id.kind
            if (isPassed || isLeftQuality || nowMs - segment.createdMs > STALE_MS) {
                unkeep(segment)
                iterator.remove()
            }
        }

        taken
    }

    /**
     * The segments after the one the player asks for, up to the head the server said exists. Of a stream that ended, up to its last one
     * as long as the server doesn't say.
     */
    private fun prefetchAfter(id: SegmentId, listeners: List<TransferListener>) {
        val started = ArrayList<Segment>()

        (stateLock).withLock {
            val head = if (headSeqNum >= 0) headSeqNum else lastSeqNum

            var num = id.num + 1
            while (num <= id.num + PREFETCH_COUNT && num <= head) {
                val next = id.withNum(num)
                if (!segments.containsKey(next.key())) {
                    if (segments.size >= MAX_SEGMENTS || keptBytes >= MAX_KEPT_BYTES) {
                        break
                    }
                    val segment = Segment(next, clock.now())
                    segments[next.key()] = segment
                    started.add(segment)
                }
                num++
            }
        }

        for (segment in started) {
            executor.execute { fetch(segment, listeners) }
        }
    }

    private fun fetch(segment: Segment, listeners: List<TransferListener>) {
        val source = upstreamFactory.createDataSource()
        for (listener in listeners) {
            source.addTransferListener(listener)
        }

        try {
            source.open(DataSpec.Builder().setUri(segment.id.uri).setFlags(segment.id.flags).build())
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(READ_BUFFER_BYTES)
            var read = source.read(buffer, 0, buffer.size)
            while (read != C.RESULT_END_OF_INPUT) {
                out.write(buffer, 0, read)
                if (out.size() > MAX_SEGMENT_BYTES) {
                    throw IOException("Segment too big to keep: ${out.size()}")
                }
                read = source.read(buffer, 0, buffer.size)
            }
            segment.data = out.toByteArray()
            segment.headers = source.responseHeaders
            val uri = source.getUri()
            segment.uri = uri ?: segment.id.uri
        } catch (e: IOException) {
            segment.data = null // the player asks for it itself
        } catch (e: RuntimeException) {
            segment.data = null // the player asks for it itself
        } finally {
            closeQuietly(source)
        }

        onFetched(segment)
    }

    private fun onFetched(segment: Segment) {
        stateLock.withLock {
            onHeaders(segment.headers)

            val data = segment.data
            if (data != null) {
                if (segments[segment.id.key()] === segment) {
                    segment.isKept = true
                    keptBytes += data.size
                } else if (!segment.isTaken) {
                    segment.data = null // dropped while it was fetched
                }
            }

            segment.done.countDown()
        }
    }

    private fun onHeaders(headers: Map<String, List<String>>?) {
        stateLock.withLock {
            val value = getHeader(headers, HEAD_SEQ_NUM) ?: return

            try {
                headSeqNum = max(headSeqNum, value.trim().toLong())
            } catch (e: NumberFormatException) {
                // Not a number: the head stays the one known
            }
        }
    }

    private fun unkeep(segment: Segment) {
        val data = segment.data
        if (segment.isKept && data != null) {
            keptBytes -= data.size
        }
        segment.isKept = false
    }

    /**
     * A segment of a track: its URL without the segment number (the track, see YouTubeMPDBuilder: format URL + "&sq=$Number$") and
     * its number
     */
    private class SegmentId private constructor(
        val base: String,
        val num: Long,
        val uri: Uri,
        val flags: Int,
        /**
         * Video or audio (mime=video/mp4): the track's other qualities and codecs have the same
         */
        val kind: String?
    ) {
        fun withNum(num: Long): SegmentId {
            val url = SEGMENT_NUM.replaceFirst(uri.toString(), "\$1sq=$num")
            return SegmentId(base, num, url.toUri(), flags, kind)
        }

        fun key(): String = "$num|$base"

        companion object {
            /**
             * Null when it's not a whole segment asked for by its number (the init segment is a byte range)
             */
            fun of(dataSpec: DataSpec): SegmentId? {
                if (dataSpec.httpMethod != DataSpec.HTTP_METHOD_GET || dataSpec.httpBody != null ||
                    dataSpec.position != 0L || dataSpec.length != C.LENGTH_UNSET.toLong() ||
                    !dataSpec.httpRequestHeaders.isEmpty()
                ) {
                    return null
                }

                val url = dataSpec.uri.toString()
                val matches = SEGMENT_NUM.findAll(url).iterator()
                val match = if (matches.hasNext()) matches.next() else return null

                val num = try {
                    match.groupValues[2].toLong()
                } catch (e: NumberFormatException) {
                    return null
                }

                val base = url.substring(0, match.range.first) + url.substring(match.range.last + 1)

                if (matches.hasNext()) { // two segment numbers: not the URL of a template
                    return null
                }

                val mimeType = dataSpec.uri.getQueryParameter("mime")
                val kind = if (mimeType != null && mimeType.indexOf('/') > 0) {
                    mimeType.substring(0, mimeType.indexOf('/'))
                } else {
                    null
                }
                return SegmentId(base, num, dataSpec.uri, dataSpec.flags, kind)
            }
        }
    }

    private class Segment(val id: SegmentId, val createdMs: Long) {
        val done = CountDownLatch(1)

        // Written by the fetch before done counts down, read after it
        @Volatile
        var data: ByteArray? = null

        @Volatile
        var headers: Map<String, List<String>>? = null

        @Volatile
        var uri: Uri? = null

        // Guarded by the prefetcher
        var isKept = false
        var isTaken = false
    }

    /**
     * The player's (one per track): reads a segment asked for ahead, or asks for it itself
     */
    private inner class PrefetchingDataSource(private val upstream: DataSource) : DataSource {
        private val listeners = ArrayList<TransferListener>()
        private var opened: DataSource? = null
        private var served: Segment? = null
        private var readPosition = 0

        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
            listeners.add(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val id = SegmentId.of(dataSpec)

            if (id == null) {
                opened = upstream
                return upstream.open(dataSpec)
            }

            val segment = take(id)

            if (segment != null && await(segment)) {
                val data = segment.data
                if (data != null) {
                    served = segment
                    readPosition = 0
                    prefetchAfter(id, ArrayList(listeners))
                    return data.size.toLong()
                }
            }

            opened = upstream
            val length = upstream.open(dataSpec)
            onHeaders(upstream.responseHeaders)
            prefetchAfter(id, ArrayList(listeners))
            return length
        }

        private fun await(segment: Segment): Boolean = try {
            segment.done.await(WAIT_MS, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException() // the player cancelled the load
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            val served = served

            if (served == null) {
                val opened = opened ?: throw IOException("Not opened")
                return opened.read(buffer, offset, readLength)
            }

            val data = checkNotNull(served.data)
            if (readLength == 0) {
                return 0
            }
            if (readPosition >= data.size) {
                return C.RESULT_END_OF_INPUT
            }

            val count = min(readLength, data.size - readPosition)
            System.arraycopy(data, readPosition, buffer, offset, count)
            readPosition += count
            return count
        }

        override fun getUri(): Uri? {
            val served = served
            if (served != null) {
                return served.uri
            }
            return opened?.getUri()
        }

        override fun getResponseHeaders(): Map<String, List<String>> {
            val served = served
            if (served != null) {
                return served.headers ?: emptyMap()
            }
            return opened?.responseHeaders ?: emptyMap()
        }

        override fun close() {
            served = null
            val opened = opened
            this.opened = null
            opened?.close()
        }
    }

    companion object {
        /**
         * Asked for past the one the player loads: with it, 1 + 3 requests of ~1.4 s each are going on for 1 s segments
         */
        private const val PREFETCH_COUNT = 3

        /**
         * A segment that's bigger isn't kept (4K at 25 Mbps is ~3 MB a second)
         */
        private const val MAX_SEGMENT_BYTES = 8 * 1024 * 1024

        /**
         * Of the segments fetched ahead and not read yet: past it, no more are asked for
         */
        private const val MAX_KEPT_BYTES = 16 * 1024 * 1024L

        /**
         * Segments asked for ahead, of all tracks: the audio, the video and the ones of a quality that was just switched from
         */
        private const val MAX_SEGMENTS = PREFETCH_COUNT * 4

        /**
         * A segment fetched ahead and not read in this time won't be (the quality changed or the player seeked)
         */
        private const val STALE_MS = 20_000L

        /**
         * The player waits for a segment asked for ahead at most this long, then asks for it itself
         */
        private const val WAIT_MS = 20_000L

        private const val READ_BUFFER_BYTES = 32 * 1024
        private const val HEAD_SEQ_NUM = "X-Head-Seqnum"
        private val SEGMENT_NUM = Regex("([?&])sq=(\\d+)")

        @VisibleForTesting
        var clock: Clock = Clock { SystemClock.elapsedRealtime() }

        /**
         * Of a stream that ended and isn't processed yet (post-live DVR): its formats are still asked for by segment number (see
         * YouTubeDashManifestFactory#parseSegmentTemplate). Null for the others, and for one whose segments are long enough to keep up
         * (see #isNeeded).
         */
        fun ofEndedStream(formatInfo: MediaItemFormatInfo, upstreamFactory: DataSource.Factory): LiveSegmentPrefetcher? {
            val segmentDurationUs = getEndedStreamSegmentDurationUs(formatInfo)

            if (!isNeeded(segmentDurationUs)) {
                return null
            }

            return LiveSegmentPrefetcher(upstreamFactory, EXECUTOR, getLastSeqNum(formatInfo, segmentDurationUs))
        }

        /**
         * Of a live stream's segment duration (see MediaItemFormatInfo#getSegmentDurationUs): 1 s for ultra low latency, 2 s for low latency
         * and 5 s for the others, whose sequential requests keep up
         */
        fun isNeeded(segmentDurationUs: Int): Boolean = segmentDurationUs > 0 && segmentDurationUs < 3_000_000

        /**
         * Of a stream that ended and is asked for by segment number: its segments' duration, as its manifest's (see
         * YouTubeDashManifestFactory#parseSegmentTemplate). Not live, its segment duration is unknown (see MediaItemFormatInfo#getSegmentDurationUs)
         * and its formats' target duration is used. 0 for a live stream and for a video.
         */
        @VisibleForTesting
        fun getEndedStreamSegmentDurationUs(formatInfo: MediaItemFormatInfo): Int {
            val formats: List<MediaFormat>? = formatInfo.adaptiveFormats

            if (formatInfo.isLive || formats == null) {
                return 0
            }

            for (format in formats) {
                if (format.url == null || !MediaFormatUtils.isLiveMedia(format)) {
                    continue
                }

                val segmentDurationUs = formatInfo.segmentDurationUs

                return if (segmentDurationUs > 0) {
                    segmentDurationUs
                } else {
                    max(format.targetDurationSec, 0) * 1_000_000
                }
            }

            return 0
        }

        /**
         * Of a stream that ended: the number of its last segment, as many as fill its length after its start one. The length is rounded to
         * the second and the target duration isn't exact, so it may be one off. -1 when its length is unknown.
         */
        @VisibleForTesting
        fun getLastSeqNum(formatInfo: MediaItemFormatInfo, segmentDurationUs: Int): Long {
            val durationMs = formatInfo.mediaDurationMs

            if (durationMs <= 0 || segmentDurationUs <= 0) {
                return -1
            }

            val count = (durationMs * 1_000 + segmentDurationUs - 1) / segmentDurationUs

            return formatInfo.startSegmentNum + count - 1
        }

        private fun getHeader(headers: Map<String, List<String>>?, name: String): String? {
            if (headers == null) {
                return null
            }

            for (entry in headers.entries) {
                if (name.equals(entry.key, ignoreCase = true) && entry.value.isNotEmpty()) {
                    return entry.value[0]
                }
            }

            return null
        }

        private fun closeQuietly(source: DataSource) {
            try {
                source.close()
            } catch (e: IOException) {
                // Its bytes are read
            }
        }

        private fun createExecutor(): Executor {
            // Two tracks with all their segments asked for ahead, and a spare
            val threads = PREFETCH_COUNT * 2 + 1
            val executor = ThreadPoolExecutor(
                threads,
                threads,
                30,
                TimeUnit.SECONDS,
                LinkedBlockingQueue(),
                threadFactory("LiveSegmentPrefetcher", isDaemon = true)
            )
            executor.allowCoreThreadTimeOut(true)
            return executor
        }

        private val EXECUTOR: Executor = createExecutor()
    }

    fun interface Clock {
        fun now(): Long
    }
}
