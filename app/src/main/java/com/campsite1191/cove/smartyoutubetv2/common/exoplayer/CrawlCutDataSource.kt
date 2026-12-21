package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import android.annotation.SuppressLint
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.upstream.Loader
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.FormatAttempts
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlaybackSpeed
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CurrentLoad
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrChunkSource
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrNextHost
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrSessionRenewal
import java.io.IOException
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * A media response of a video that crawls is ended where it got to, as one whose read times out is, and the player plays on from its
 * buffer meanwhile. SABR's chunk ends with what came, the stream moves to its next host (see DefaultSabrChunkSource#onChunkLoadCompleted),
 * the next request asks for the rest of the segment, and the start of it the server sends again isn't queued twice (see
 * SabrSampleDeduplicator). DASH's load fails, and is tried again at once from the byte it got to (see ContainerMediaChunk#load), on the
 * fallback host (see GoogleVideoFallbackDataSource, which this source is under): nothing comes twice. P7RH14PQ Wr4er9npv5c:
 * after 13m28s of 4K at 43.6 Mbps, one video response brought 1.29 MB in 43 s (240 kbps of a 6.0 Mbps format), its bytes never 4 s apart
 * (the read timeout), the picture stopped 23 s into it, and the stall's fix lowered the video to 360p. The reload's connection loaded at
 * 17 Mbps, and the user's 4K played the last 7 minutes with no stall.<br></br>
 * Crawls: over its last CRAWL_WINDOW_MS, from its first byte on, its bytes kept coming (see MAX_WINDOW_GAP_MS) slower than its format
 * plays (the format's average bitrate times the speed) and CRAWL_RATIO times slower than this source's responses came before (at least
 * MIN_PROVEN_RESPONSES of them). A line slower than the format isn't cut: its responses all come that slowly, and the stall's fixes are
 * for it. A body held before its first byte is left to the read timeout.<br></br>
 * Only the requests flagged FLAG_MEDIA_AT_LINE_SPEED (a video's, not a live stream's: its server may hold a request at its head).<br></br>
 * Crawling again after a cut, its next host crawling too, a SABR stream asks for a new session as well (see SabrSessionRenewal), swapped
 * in while the player plays what it buffered: before the buffer runs out, not after. KQTV8EAX #2: 4K60 at 48 Mbps for 3m32s, then a
 * response crawled at 5.5 Mbps on server 1, the next host's at 1.85 Mbps, and the next one at 280 kbps for 29 s, uncut; the buffer ran
 * out, and the reload 26 s into the stall, on other servers, played at once. A response that crawls with a session older than the one
 * in use is ended for its rest to be asked with the new one.<br></br>
 * At most MAX_CUTS of a session in CUTS_WINDOW_MS: a line that slowed for good crawls on every host and with every session, and the
 * stall's fixes take over (see ErrorFixerController#onBuffering).
 */
class CrawlCutDataSource private constructor(private val upstream: DataSource) :
    DataSource, SabrNextHost.Receiver, SabrSessionRenewal.Receiver {

    /**
     * Of this source's responses, the ones told (see #close): their bytes, and the time from their headers to their last byte
     */
    private var provenBytes = 0L
    private var provenMs = 0L
    private var provenResponses = 0

    /**
     * Its responses cut, oldest first, as {when, the session they were asked with (-1 when not known)}
     */
    private val cutTimes = ArrayDeque<LongArray>()

    /**
     * Of the SABR stream whose requests it makes (see DefaultSabrChunkSource), null for none (DASH's, a live stream's): set before its
     * loads, read on their thread
     */
    @Volatile
    private var sessionRenewal: SabrSessionRenewal? = null

    /**
     * Of the response open: null for none
     */
    private var dataSpec: DataSpec? = null
    private var isWatched = false
    private var isCut = false
    private var openedAt = 0L
    private var lastByteAt = 0L
    private var bytes = 0L
    private var averageKbps = 0

    /**
     * The session it was asked with (see SabrSessionRenewal#getRequestSessionId), -1 when not known; whether it asked for a new one
     */
    private var sessionId = -1
    private var isRenewalAsked = false
    private var load: String? = null

    /**
     * Its progress as {when, bytes so far}, the first at its first byte, oldest first: the first is the last at or before the window's
     * start once it's that old
     */
    private val samples = ArrayList<LongArray>()

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun setNextHost(nextHost: SabrNextHost?) {
        val upstream = upstream
        if (upstream is SabrNextHost.Receiver) {
            upstream.setNextHost(nextHost)
        }
    }

    override fun setSessionRenewal(renewal: SabrSessionRenewal?) {
        sessionRenewal = renewal
    }

    // Our own flag (see SabrChunkSource): lint only knows Media3's DataSpec flags
    @SuppressLint("WrongConstant")
    override fun open(spec: DataSpec): Long {
        dataSpec = null
        isWatched = false
        val length = upstream.open(spec)
        val renewal = sessionRenewal
        dataSpec = spec
        isWatched = spec.isFlagSet(SabrChunkSource.FLAG_MEDIA_AT_LINE_SPEED)
        isCut = false
        sessionId = renewal?.getRequestSessionId() ?: -1
        isRenewalAsked = false
        openedAt = clock.now()
        lastByteAt = -1
        bytes = 0
        samples.clear()

        // The format it's of, as the load's chunk says: what it plays at
        val loadable = CurrentLoad.getCurrentLoadable()
        val format = (loadable as? Chunk)?.trackFormat
        averageKbps = if (format != null) averageBitrates.getAverageKbps(format.id) else -1
        load = describeLoad(format)

        return length
    }

    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        val read = upstream.read(buffer, offset, readLength)

        if (!isWatched || read <= 0) {
            return read
        }

        val now = clock.now()
        onBytes(read, now)

        if (isCrawling(now)) {
            onCrawl(now)
        }

        return read
    }

    override fun getUri(): Uri? = upstream.getUri()

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.getResponseHeaders()

    override fun close() {
        // Told as one before the next: how fast the line went (a cut one is how it crawled)
        if (dataSpec != null && isWatched && !isCut && bytes >= MIN_PROVEN_BYTES && lastByteAt > openedAt) {
            provenBytes += bytes
            provenMs += lastByteAt - openedAt
            provenResponses++
        }

        dataSpec = null
        isWatched = false
        samples.clear()
        upstream.close()
    }

    private fun onBytes(read: Int, now: Long) {
        bytes += read
        lastByteAt = now

        if (samples.isEmpty() || now - samples[samples.size - 1][0] >= SAMPLE_MS) {
            samples.add(longArrayOf(now, bytes))
        }

        while (samples.size > 1 && samples[1][0] <= now - CRAWL_WINDOW_MS) {
            samples.removeAt(0)
        }
    }

    /**
     * It crawls (see #isCrawling): ended for its rest to be asked for again, on the stream's next host, or with the session swapped in
     * since it was asked. Crawling with a session that had a cut already (its next host crawls too), a new session is asked for as well.
     * At most MAX_CUTS of a session in CUTS_WINDOW_MS.
     */
    private fun onCrawl(now: Long) {
        val renewal = sessionRenewal

        // A new session came while it crawled (asked for by this track's crawl or the other's): its rest is asked with it. Not counted
        // toward the new one's cuts.
        if (renewal != null && sessionId >= 0 && renewal.getSessionId() != sessionId) {
            cut(now, SESSION_RENEWAL_MOVED)
            return
        }

        val cuts = countCuts(now, sessionId)
        var sessionRenewalResult: String? = null

        // Once a response: the ask is refused while one is under way or soon after the last (see SabrManifest#requestSessionRenewal)
        if (renewal != null && cuts > 0 && !isRenewalAsked) {
            isRenewalAsked = true

            if (renewal.renewSession(sessionId)) {
                sessionRenewalResult = SESSION_RENEWAL_ASKED
            }
        }

        if (cuts < MAX_CUTS) {
            cut(now, sessionRenewalResult)
        }
    }

    /**
     * Of the session given (-1: of the responses whose session isn't known), in the last CUTS_WINDOW_MS
     */
    private fun countCuts(now: Long, sessionId: Int): Int {
        while (cutTimes.isNotEmpty() && now - cutTimes.peekFirst()[0] > CUTS_WINDOW_MS) {
            cutTimes.removeFirst()
        }

        var count = 0

        for (cut in cutTimes) {
            if (cut[1] == sessionId.toLong()) {
                count++
            }
        }

        return count
    }

    /**
     * See the class's
     */
    private fun isCrawling(now: Long): Boolean {
        if (averageKbps <= 0 || provenResponses < MIN_PROVEN_RESPONSES || provenMs <= 0 || samples.isEmpty()) {
            return false
        }

        val from = samples[0]
        val windowMs = now - from[0]

        if (windowMs < CRAWL_WINDOW_MS || getLongestGapMs(now) > MAX_WINDOW_GAP_MS) {
            return false
        }

        val speed = PlaybackSpeed.get()
        val neededKbps = Math.round(averageKbps * (if (speed > 0) speed else 1f)).toLong()
        val kbps = getKbps(windowMs, from)

        return kbps < neededKbps && kbps * CRAWL_RATIO < getProvenKbps()
    }

    /**
     * Ended as a read that times out (see SabrMatroskaAdapter, SabrFragmentedMp4Adapter): the chunk ends with what came, and the
     * stream asks for the rest on its next host
     *
     * @param sessionRenewal what it did of the stream's session (see SESSION_RENEWAL_ASKED), null for nothing
     */
    private fun cut(now: Long, sessionRenewal: String?) {
        val dataSpec = checkNotNull(dataSpec)
        val from = samples[0]
        val kbps = getKbps(now - from[0], from)
        val provenKbps = getProvenKbps()
        val host = dataSpec.uri.host
        val load = load
        isCut = true
        cutTimes.addLast(longArrayOf(now, sessionId.toLong()))
        Log.d(
            TAG,
            String.format(
                "%s crawled at %s kbps after %s KB, the responses before at %s kbps: ended for the rest to be asked again (session %s)",
                load, kbps, bytes / 1024, provenKbps, sessionRenewal
            )
        )
        Utils.post { FormatAttempts.onCrawlCut(load, kbps, provenKbps, host, sessionRenewal) }

        throw HttpDataSourceException(
            CrawlCutException(String.format(Locale.US, "crawled at %d kbps (%s)", kbps, host)),
            dataSpec,
            HttpDataSourceException.TYPE_READ
        )
    }

    /**
     * Of the window's notes of its progress, and the last of them to now: the longest time between two
     */
    private fun getLongestGapMs(now: Long): Long {
        var longest = 0L
        var previous = samples[0][0]

        for (i in 1 until samples.size) {
            val at = samples[i][0]
            longest = max(longest, at - previous)
            previous = at
        }

        return max(longest, now - previous)
    }

    private fun getKbps(windowMs: Long, from: LongArray): Long {
        // Bytes per ms * 8 is kbit/s
        return if (windowMs > 0) (bytes - from[1]) * 8 / windowMs else -1
    }

    private fun getProvenKbps(): Long = if (provenMs > 0) provenBytes * 8 / provenMs else -1

    companion object {
        private const val TAG = "CrawlCutDataSource"

        /**
         * How long a response is measured over: a fast one brings several MB in it
         */
        @JvmField
        val CRAWL_WINDOW_MS = 3_000L

        /**
         * Slower than the responses before by this much or more (see FormatAttempts#isFarTooSlow's)
         */
        @JvmField
        val CRAWL_RATIO = 4

        /**
         * A source's responses before it, to tell how fast the line is
         */
        @JvmField
        val MIN_PROVEN_RESPONSES = 3

        /**
         * Of a response told as one before it: a smaller one (e.g. an answer with no media) says little of the line
         */
        @JvmField
        val MIN_PROVEN_BYTES = 64 * 1024L

        /**
         * A response's progress is noted this often
         */
        private const val SAMPLE_MS = 100L

        /**
         * In the window, no two notes of its progress further apart than this: its bytes kept coming, slowly. A response that stood still for
         * a while under the read timeout and then went on isn't a crawl: cut as it went on, it would be cut as it recovered.
         */
        @JvmField
        val MAX_WINDOW_GAP_MS = 1_000L

        @JvmField
        val MAX_CUTS = 2

        @JvmField
        val CUTS_WINDOW_MS = 10 * 60_000L

        /**
         * What a cut did of the stream's session (see FormatAttempts#onCrawlCut): asked for a new one, its next host having crawled too, or
         * ended a response of the session before the one swapped in
         */
        private const val SESSION_RENEWAL_ASKED = "asked"
        private const val SESSION_RENEWAL_MOVED = "moved"

        @JvmField
        @VisibleForTesting
        var clock: Clock = Clock { SystemClock.elapsedRealtime() }

        @JvmField
        @VisibleForTesting
        var averageBitrates: AverageBitrates = AverageBitrates { id -> FormatAttempts.getFormatAverageKbps(id) }

        @JvmStatic
        fun wrap(factory: DataSource.Factory): DataSource.Factory =
            DataSource.Factory { CrawlCutDataSource(factory.createDataSource()) }

        @JvmStatic
        @VisibleForTesting
        fun create(upstream: DataSource): DataSource = CrawlCutDataSource(upstream)

        /**
         * "video chunk", "audio chunk", as LoadsInFlight's loads
         */
        private fun describeLoad(format: Format?): String? {
            if (format == null) {
                return null
            }

            var trackType = MimeTypes.getTrackType(format.sampleMimeType)

            if (trackType == C.TRACK_TYPE_UNKNOWN) {
                trackType = MimeTypes.getTrackType(format.containerMimeType)
            }

            return if (trackType == C.TRACK_TYPE_VIDEO) {
                FormatAttempts.LOAD_VIDEO_CHUNK
            } else if (trackType == C.TRACK_TYPE_AUDIO) {
                "audio chunk"
            } else {
                "chunk"
            }
        }
    }

    fun interface Clock {
        fun now(): Long
    }

    fun interface AverageBitrates {
        /**
         * Of the format with this id (its itag), -1 when not known
         */
        fun getAverageKbps(id: String?): Int
    }
}
