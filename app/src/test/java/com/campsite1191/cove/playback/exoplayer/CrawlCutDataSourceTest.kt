package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.chunk.Chunk
import com.campsite1191.cove.media.sabr.SabrChunkSource
import com.campsite1191.cove.media.sabr.SabrNextHost
import com.campsite1191.cove.media.sabr.SabrSessionRenewal
import com.campsite1191.cove.media.sabr.parser.SabrStream
import com.campsite1191.cove.playback.exoplayer.other.CurrentLoad
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P7RH14PQ Wr4er9npv5c: after 13m28s of 4K at 43.6 Mbps, one video response brought 1.29 MB in 43 s (240 kbps of a 6.0 Mbps format),
 * never 4 s without a byte, and the stall's fix lowered the video to 360p. A response that crawls on a line that has shown it's faster is
 * ended where it got to, as a read that times out, for the rest to be asked for again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CrawlCutDataSourceTest {
    private var now = 1_000_000L
    private lateinit var upstream: FakeUpstream
    private lateinit var source: DataSource

    @Before
    fun setUp() {
        CrawlCutDataSource.clock = CrawlCutDataSource.Clock { now }
        upstream = FakeUpstream()
        source = CrawlCutDataSource.create(upstream)
        CurrentLoad.setCurrentLoad(chunk(VIDEO), Thread.currentThread())
    }

    @After
    fun tearDown() {
        CrawlCutDataSource.clock = CrawlCutDataSource.Clock { SystemClock.elapsedRealtime() }
        CurrentLoad.setCurrentLoad(null, null)
        CrawlCutDataSource.playbackSpeed = 1f
    }

    @Test
    fun aCrawlAfterFastResponsesIsEndedAsAReadThatTimesOut() {
        loadFast(3)

        // 240 kbps: 3 KB every 100 ms
        val error = read(MEDIA, 3_000, 100, 600)

        assertNotNull("not cut", error)
        val e = error!!
        assertTrue(e is HttpDataSourceException)
        assertTrue(e.cause is CrawlCutException)
        assertTrue(e.cause!!.message, e.cause!!.message!!.endsWith("($HOST)"))
        // What the SABR adapters end a chunk with, as a read that times out (see SabrFragmentedMp4Adapter#read)
        assertSame(e, SabrStream.getConnectionError(IllegalStateException(e)))
        // Measured over its first 3 s from its first byte
        assertTrue(upstream.elapsedMs.toString(), upstream.elapsedMs >= CrawlCutDataSource.CRAWL_WINDOW_MS)
        assertTrue(upstream.elapsedMs.toString(), upstream.elapsedMs < CrawlCutDataSource.CRAWL_WINDOW_MS + 500)
        source.close()
    }

    /**
     * A line slower than the format: every response came that slowly, the stall's fixes are for it
     */
    @Test
    fun aLineThatWasNeverFasterIsntCut() {
        repeat(3) {
            assertNull(read(MEDIA, 3_000, 100, 40))
            source.close()
        }

        assertNull(read(MEDIA, 3_000, 100, 100))
        source.close()
    }

    /**
     * Slower than before, but faster than the format plays: the buffer grows all the same
     */
    @Test
    fun aResponseFasterThanTheFormatPlaysIsntCut() {
        loadFast(3)

        // 8 Mbps: 100 KB every 100 ms, a fifth of the 40 Mbps before
        assertNull(read(MEDIA, 100_000, 100, 60))
        source.close()
    }

    /**
     * At 2x the format plays twice as fast: 8 Mbps of a 6 Mbps format is too slow then
     */
    @Test
    fun theSpeedIsWhatTheFormatPlaysAt() {
        CrawlCutDataSource.playbackSpeed = 2f
        loadFast(3)

        assertNotNull(read(MEDIA, 100_000, 100, 60))
        source.close()
    }

    @Test
    fun aLiveStreamsResponseIsntCut() {
        loadFast(3)

        assertNull(read(LIVE_MEDIA, 3_000, 100, 100))
        source.close()
    }

    /**
     * Too few responses before it to tell the line's speed
     */
    @Test
    fun aCrawlWithTooFewResponsesBeforeIsntCut() {
        loadFast(CrawlCutDataSource.MIN_PROVEN_RESPONSES - 1)

        assertNull(read(MEDIA, 3_000, 100, 100))
        source.close()
    }

    /**
     * A format whose average isn't known: what it plays at isn't either
     */
    @Test
    fun aFormatWithNoAverageIsntCut() {
        CurrentLoad.setCurrentLoad(
            chunk(Format.Builder().setId("noAverage").setSampleMimeType(MimeTypes.VIDEO_VP9).build()),
            Thread.currentThread()
        )
        loadFast(3)

        assertNull(read(MEDIA, 3_000, 100, 100))
        source.close()
    }

    /**
     * A line that slowed for good crawls on every host: two cuts in 10 minutes, then the stall's fixes
     */
    @Test
    fun atMostTwoCutsInTenMinutes() {
        loadFast(3)

        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertNull(read(MEDIA, 3_000, 100, 100))
        source.close()

        now += CrawlCutDataSource.CUTS_WINDOW_MS
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
    }

    /**
     * KQTV8EAX #2: a response crawled at 5.5 Mbps on server 1, the next host's at 1.85 Mbps. Crawling again after a cut, its next host
     * crawling too, a new session is asked for with the cut: before the buffer runs out, not after.
     */
    @Test
    fun aCrawlAgainAfterACutAsksForANewSession() {
        val renewal = renew()
        loadFast(3)

        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertEquals("the first cut moves to the next host only", emptyList<Int>(), renewal.asks)

        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertEquals(listOf(0), renewal.asks)
    }

    /**
     * A new session came while a response of the one before crawled: its rest is asked with the new one, and the new one has cuts of its
     * own, its second crawl asking for another session
     */
    @Test
    fun aCrawlOfTheSessionBeforeIsCutForTheNewOne() {
        val renewal = renew()
        loadFast(3)
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()

        // Asked with session 0, swapped for 1 since
        renewal.session = 1
        assertNotNull("not cut for the new session", read(MEDIA, 3_000, 100, 600))
        source.close()

        renewal.requestSession = 1
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertEquals(listOf(0, 1), renewal.asks)
    }

    /**
     * Two cuts of the session, and the new one wasn't had (e.g. one asked for lately): it crawls on uncut, a new session asked for once
     */
    @Test
    fun aCrawlPastTheSessionsCutsAsksAgainUncut() {
        val renewal = renew()
        renewal.isAskTaken = false
        loadFast(3)
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()
        assertNotNull(read(MEDIA, 3_000, 100, 600))
        source.close()

        assertNull(read(MEDIA, 3_000, 100, 100))
        source.close()
        assertEquals(listOf(0, 0), renewal.asks)
    }

    /**
     * A body held before its first byte is the read timeout's: the window begins at the first byte
     */
    @Test
    fun theWindowBeginsAtTheFirstByte() {
        loadFast(3)
        upstream.firstByteDelayMs = 2_500

        assertNotNull(read(MEDIA, 3_000, 100, 600))
        assertTrue(
            upstream.elapsedMs.toString(),
            upstream.elapsedMs >= 2_500 + CrawlCutDataSource.CRAWL_WINDOW_MS
        )
        source.close()
    }

    /**
     * The stream's next host is given to the source under it (see SabrInitRetryDataSource)
     */
    @Test
    fun theNextHostIsPassedOn() {
        val nextHost = object : SabrNextHost {
            override fun moveToNextHost(unansweredUrl: String): String? = null
        }

        (source as SabrNextHost.Receiver).updateNextHost(nextHost)

        assertSame(nextHost, upstream.passedNextHost)
    }

    private fun renew(): FakeRenewal {
        val renewal = FakeRenewal()
        (source as SabrSessionRenewal.Receiver).updateSessionRenewal(renewal)

        return renewal
    }

    /**
     * Responses of 1 MB at 40 Mbps
     */
    private fun loadFast(count: Int) {
        repeat(count) {
            assertNull(read(MEDIA, 100_000, 20, 10))
            source.close()
        }
    }

    /**
     * Opens the request and reads it to its end, each read bringing bytesPerRead after msPerRead
     *
     * @return the error a read ended with, null when it was read to its end
     */
    private fun read(dataSpec: DataSpec, bytesPerRead: Int, msPerRead: Long, reads: Int): IOException? {
        upstream.serve(bytesPerRead, msPerRead, reads)
        source.open(dataSpec)
        val buffer = ByteArray(bytesPerRead)

        try {
            while (source.read(buffer, 0, buffer.size) != C.RESULT_END_OF_INPUT) {
                // Read on
            }
        } catch (e: IOException) {
            return e
        }

        return null
    }

    private fun chunk(format: Format): Chunk = object : Chunk(FakeUpstream(), DataSpec(URI), C.DATA_TYPE_MEDIA, format, 0, null, 0L, 1_000_000L, null) {
        override fun cancelLoad() {
        }

        override fun load() {
            fail("not loaded")
        }
    }

    /**
     * The stream's sessions, as the test sets them, and the renewals asked for, by the session the request was made with
     */
    private class FakeRenewal : SabrSessionRenewal {
        var session = 0
        var requestSession = 0
        var isAskTaken = true
        val asks = ArrayList<Int>()

        override val sessionIdValue: Int get() = session

        override val requestSessionId: Int get() = requestSession

        override fun renewSession(requestSessionId: Int): Boolean {
            asks.add(requestSessionId)

            return isAskTaken
        }
    }

    /**
     * Gives each read its bytes after its time on the test's clock
     */
    private inner class FakeUpstream :
        DataSource,
        SabrNextHost.Receiver {
        var bytesPerRead = 0
        var msPerRead = 0L
        var readsLeft = 0
        var firstByteDelayMs = 0L
        var isFirstRead = false
        var elapsedMs = 0L
        var passedNextHost: SabrNextHost? = null

        fun serve(bytesPerRead: Int, msPerRead: Long, reads: Int) {
            this.bytesPerRead = bytesPerRead
            this.msPerRead = msPerRead
            readsLeft = reads
        }

        override fun updateNextHost(nextHost: SabrNextHost?) {
            this.passedNextHost = nextHost
        }

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            isFirstRead = true
            elapsedMs = 0
            return C.LENGTH_UNSET.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            if (readsLeft <= 0) {
                return C.RESULT_END_OF_INPUT
            }

            val ms = msPerRead + if (isFirstRead) firstByteDelayMs else 0
            isFirstRead = false
            now += ms
            elapsedMs += ms
            readsLeft--

            return minOf(readLength, bytesPerRead)
        }

        override fun getUri(): Uri? = null

        override fun getResponseHeaders(): Map<String, List<String>> = emptyMap()

        override fun close() {
        }
    }

    private companion object {
        private const val HOST = "rr3---sn-test.googlevideo.com"
        private val URI = Uri.parse("https://$HOST/videoplayback")
        private val MEDIA = DataSpec.Builder()
            .setUri(URI)
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(byteArrayOf(0))
            .setPosition(0)
            .setLength(C.LENGTH_UNSET.toLong())
            .setFlags(SabrChunkSource.FLAG_MEDIA_AT_LINE_SPEED)
            .build()

        /**
         * A live stream's: its server may hold it at its head
         */
        private val LIVE_MEDIA = DataSpec.Builder()
            .setUri(URI)
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(byteArrayOf(0))
            .setPosition(0)
            .setLength(C.LENGTH_UNSET.toLong())
            .setFlags(0)
            .build()

        /**
         * The 4K VP9's average, P7RH14PQ's videoAverageBitrateKbps
         */
        private const val AVERAGE_KBPS = 5_976
        private val VIDEO = Format.Builder()
            .setId("313")
            .setLabel(null)
            .setContainerMimeType(MimeTypes.VIDEO_WEBM)
            .setSampleMimeType(MimeTypes.VIDEO_VP9)
            .setCodecs("vp9")
            .setAverageBitrate(AVERAGE_KBPS * 1000)
            .setWidth(3840)
            .setHeight(2160)
            .setFrameRate(30f)
            .setSelectionFlags(0)
            .setRoleFlags(0)
            .build()
    }
}
