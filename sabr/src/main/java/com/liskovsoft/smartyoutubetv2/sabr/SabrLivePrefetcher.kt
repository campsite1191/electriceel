package com.liskovsoft.smartyoutubetv2.sabr

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.util.Log
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Collections
import java.util.TreeMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Asks for the next segments of a live stream with short segments (ultra low latency: 1 s) while the player loads one, as
 * LiveSegmentPrefetcher does for DASH. An edge answers a SABR request for a segment it hasn't cached in about a second however old
 * the segment is, and the player asks for one segment of a track at a time: 1 s segments came at 0.8x of real time, and the stream
 * stalled every 25 s (seen 2026-11-15). Requests in parallel are answered in the same time each.
 *
 * A response fetched ahead is the one the player's own request for that segment gets: it's read from memory then, not asked again.
 * Only segments the server said exist (see LiveMetadata) are asked for ahead: a later one is held until it exists.
 *
 * Asked for on the playback thread, and on a seek's chunk's loading thread (see FirstSegmentDataSource).
 */
internal class SabrLivePrefetcher(
    private val dataSourceFactory: DataSource.Factory,
    @Nullable private val transferListener: TransferListener?
) {
    /**
     * Of the format asked for ahead, by the sequence number of the segment each response is for
     */
    private val fetches = TreeMap<Long, Fetch>()
    private var itag = -1

    /**
     * Nothing is asked for ahead before (elapsed realtime), see BURST_PAUSE_MS
     */
    @Volatile
    private var pausedUntilMs: Long = 0

    /**
     * The player's request for a segment: served by the response fetched ahead for it, if any. The ones for earlier segments won't be.
     *
     * @param upstream asked when there's none, or when it failed
     */
    @Synchronized
    fun dataSourceFor(itag: Int, sequenceNumber: Long, upstream: DataSource): DataSource {
        if (itag != this.itag) {
            return upstream
        }

        var fetch: Fetch? = null
        val it = fetches.entries.iterator()

        while (it.hasNext()) {
            val entry = it.next()

            if (entry.key > sequenceNumber) {
                break
            }

            if (entry.key == sequenceNumber) {
                fetch = entry.value
            }

            it.remove()
        }

        return if (fetch != null) PrefetchedDataSource(fetch, upstream) else upstream
    }

    /**
     * Asks for the segment ahead, unless it was already
     *
     * @param dataSpec the request for it (see SabrManifest#createLiveRequestAfter)
     */
    @Synchronized
    fun prefetch(itag: Int, sequenceNumber: Long, dataSpec: DataSpec, maxBytes: Int) {
        if (itag != this.itag) {
            clear()
            this.itag = itag
        }

        if (fetches.containsKey(sequenceNumber) || SystemClock.elapsedRealtime() < pausedUntilMs) {
            return
        }

        val dataSource = dataSourceFactory.createDataSource()

        if (transferListener != null) {
            dataSource.addTransferListener(transferListener) // what's fetched counts in the bandwidth estimate
        }

        val fetch = Fetch(sequenceNumber)
        fetches[sequenceNumber] = fetch
        sExecutor.execute {
            fetch.load(dataSource, dataSpec, maxBytes) {
                pausedUntilMs = SystemClock.elapsedRealtime() + BURST_PAUSE_MS
            }
        }
    }

    /**
     * A seek or another format: what's asked for ahead won't be read
     */
    @Synchronized
    fun clear() {
        fetches.clear()
        itag = -1
    }

    /**
     * A response asked for ahead
     */
    @VisibleForTesting
    class Fetch(@JvmField val sequenceNumber: Long) {
        private val done = CountDownLatch(1)

        @Volatile
        @Nullable
        private var data: ByteArray? = null

        @Volatile
        @Nullable
        private var error: IOException? = null

        /**
         * @param onBurst run when the response is a burst, bigger than the given size (see MAX_RESPONSE_SEGMENTS), before it's done
         */
        fun load(dataSource: DataSource, dataSpec: DataSpec, maxBytes: Int, onBurst: Runnable) {
            val startMs = SystemClock.elapsedRealtime()

            try {
                dataSource.open(dataSpec)
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(READ_BUFFER_BYTES)
                var read: Int

                while (true) {
                    read = dataSource.read(buffer, 0, buffer.size)

                    if (read == C.RESULT_END_OF_INPUT) {
                        break
                    }

                    out.write(buffer, 0, read)

                    if (out.size() > maxBytes) {
                        onBurst.run()
                        throw IOException("A burst: over $maxBytes bytes")
                    }
                }

                data = out.toByteArray()
                Log.d(
                    TAG, "Segment $sequenceNumber: ${out.size()} bytes in " +
                            (SystemClock.elapsedRealtime() - startMs) + " ms"
                )
            } catch (e: IOException) {
                error = e
                Log.w(TAG, "Segment $sequenceNumber failed: ${e.message}")
            } catch (e: RuntimeException) {
                error = IOException(e)
                Log.w(TAG, "Segment $sequenceNumber failed: ${e.message}")
            } finally {
                try {
                    dataSource.close()
                } catch (ignored: IOException) {
                    // read already
                }

                done.countDown()
            }
        }

        /**
         * @return the response, null when it failed or didn't come in time
         */
        @Nullable
        @Throws(InterruptedIOException::class)
        fun await(timeoutMs: Long): ByteArray? {
            try {
                if (!done.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                    return null
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Canceled while waiting for a segment asked for ahead")
            }

            return if (error == null) data else null
        }

        @VisibleForTesting
        fun complete(@Nullable data: ByteArray?, @Nullable error: IOException?) {
            this.data = data
            this.error = error
            done.countDown()
        }
    }

    /**
     * Of a live seek's chunk: which segment it brings first isn't known before it comes, so the ones after it are asked for as soon as
     * it has (see DefaultSabrChunkSource#maybePrefetch), not once the chunk is loaded. The check runs before each read, on the chunk's
     * loading thread, till it says it's done: the extractor has parsed what was read before. Not once the load was canceled.
     */
    @VisibleForTesting
    class FirstSegmentDataSource(
        private val upstream: DataSource,
        private val check: Check
    ) : DataSource {
        interface Check {
            /**
             * @return whether it's done: not run again
             */
            fun run(): Boolean
        }

        private var isDone = false

        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            return upstream.open(dataSpec)
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            if (!isDone && !Thread.currentThread().isInterrupted) {
                isDone = check.run()
            }

            return upstream.read(buffer, offset, readLength)
        }

        @Nullable
        override fun getUri(): Uri? {
            return upstream.getUri()
        }

        override fun getResponseHeaders(): Map<String, List<String>> {
            return upstream.getResponseHeaders()
        }

        @Throws(IOException::class)
        override fun close() {
            upstream.close()
        }
    }

    /**
     * Reads the response asked for ahead, else (it failed, or didn't come in time) asks upstream
     */
    @VisibleForTesting
    class PrefetchedDataSource(
        private val fetch: Fetch,
        private val upstream: DataSource
    ) : DataSource {
        @Nullable
        private var data: ByteArray? = null
        private var position = 0
        private var isUpstream = false

        @Nullable
        private var uri: Uri? = null

        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            data = fetch.await(WAIT_MS)
            uri = dataSpec.uri

            if (data == null) {
                Log.w(TAG, "Segment ${fetch.sequenceNumber} asked for ahead didn't come: asking again")
                isUpstream = true
                return upstream.open(dataSpec)
            }

            // A load retried after an error resumes where it stopped (see ContainerMediaChunk#load)
            position = Math.min(Math.max(dataSpec.position, 0), data!!.size.toLong()).toInt()
            return (data!!.size - position).toLong()
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            if (isUpstream) {
                return upstream.read(buffer, offset, readLength)
            }

            if (data == null || position >= data!!.size) {
                return C.RESULT_END_OF_INPUT
            }

            val length = Math.min(readLength, data!!.size - position)
            System.arraycopy(data!!, position, buffer, offset, length)
            position += length
            return length
        }

        @Nullable
        override fun getUri(): Uri? {
            return if (isUpstream) upstream.getUri() else uri
        }

        override fun getResponseHeaders(): Map<String, List<String>> {
            return if (isUpstream) upstream.getResponseHeaders() else emptyMap()
        }

        @Throws(IOException::class)
        override fun close() {
            if (isUpstream) {
                isUpstream = false
                upstream.close()
            }

            data = null
        }
    }

    companion object {
        private val TAG = SabrLivePrefetcher::class.java.simpleName

        /**
         * Asked for past the one the player loads: with it, 1 + 3 requests of about a second each are going on for 1 s segments
         */
        const val PREFETCH_COUNT = 3

        /**
         * Prefetched for segments shorter than this: a 5 s segment is loaded faster than it plays
         */
        const val MAX_SEGMENT_DURATION_SEC = 2

        /**
         * Of a response asked for ahead that holds one segment, in segments of the format's bitrate (one more for each further segment it
         * holds): a bigger one is the server's burst toward its readahead (15 s, seen at the start of a stream on 2026-11-15: over 8 MB for
         * a 2 s segment of 1440p), not a segment
         */
        private const val MAX_RESPONSE_SEGMENTS = 2.5f

        /**
         * Of the segments a response is taken to hold (see DefaultSabrChunkSource#maybePrefetch): 3 behind the head of a 1 s stream
         * (2026-11-15). More is a burst toward the readahead, which MAX_RESPONSE_SEGMENTS still tells.
         */
        const val MAX_SEGMENTS_PER_RESPONSE = 4

        private const val MIN_RESPONSE_BYTES = 1024 * 1024
        private const val MAX_RESPONSE_BYTES = 12 * 1024 * 1024

        /**
         * After a burst, nothing is asked for ahead for this long: the server sends plenty, and the requests ahead would each be answered
         * with the same burst
         */
        private const val BURST_PAUSE_MS = 10_000L

        /**
         * The player waits for a response asked for ahead at most this long, then asks itself
         */
        private const val WAIT_MS = 10_000L
        private const val READ_BUFFER_BYTES = 32 * 1024
        private val sExecutor: Executor = createExecutor()

        /**
         * Of a response asked for ahead: about its segments of the format, a few more at most (see MAX_RESPONSE_SEGMENTS)
         *
         * @param bitrate the format's, in bits per second
         * @param segments how many a response holds (see MAX_SEGMENTS_PER_RESPONSE)
         */
        @JvmStatic
        fun getMaxResponseBytes(bitrate: Int, segmentDurationMs: Long, segments: Int): Int {
            val segmentBytes = if (bitrate > 0) bitrate / 8L * segmentDurationMs / 1_000 else 0L
            val maxBytes = (segmentBytes * (segments - 1 + MAX_RESPONSE_SEGMENTS)).toLong()

            return Math.max(MIN_RESPONSE_BYTES.toLong(), Math.min(MAX_RESPONSE_BYTES.toLong(), maxBytes)).toInt()
        }

        private fun createExecutor(): Executor {
            val count = AtomicInteger()
            val executor = ThreadPoolExecutor(
                PREFETCH_COUNT * 2, PREFETCH_COUNT * 2, 30, TimeUnit.SECONDS, LinkedBlockingQueue(),
                { runnable ->
                    val thread = Thread(runnable, "SabrLivePrefetcher-" + count.incrementAndGet())
                    thread.isDaemon = true
                    thread
                })
            executor.allowCoreThreadTimeOut(true)
            return executor
        }
    }
}
