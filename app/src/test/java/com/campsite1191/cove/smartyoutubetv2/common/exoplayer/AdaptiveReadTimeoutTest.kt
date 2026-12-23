package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * The media's read timeout, fitted to the path (see AdaptiveReadTimeout). 8NH2G7GE: a 57 s start, four answers cut at 4.0 s where the
 * next ones came at 3.8-4.0 s.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AdaptiveReadTimeoutTest {
    private val now = longArrayOf(1_000_000)
    private val shortSource = FakeSource()
    private val longSource = FakeSource()

    @Before
    fun setUp() {
        AdaptiveReadTimeout.reset()
        AdaptiveReadTimeout.clock = AdaptiveReadTimeout.Clock { now[0] }
    }

    @After
    fun tearDown() {
        AdaptiveReadTimeout.reset()
        AdaptiveReadTimeout.clock = AdaptiveReadTimeout.Clock { SystemClock.elapsedRealtime() }
    }

    /**
     * Z6EFKABX 17:05:09: connects of 2.8-4.2 s at a start, then three answers cut at 4.0 s, each opened before the first of them timed
     * out. A slow connect gives the long limit to the requests after it, and keeps the SABR init answer's connection (see
     * SabrExtractorInput#setInitReadPolicy), for a while.
     */
    @Test
    fun aSlowConnectGivesTheLongLimitAndKeepsTheInitConnectionForAWhile() {
        AdaptiveReadTimeout.onConnected(AdaptiveReadTimeout.SLOW_CONNECT_MS - 1)
        assertFalse(AdaptiveReadTimeout.isStretched())
        assertFalse(AdaptiveReadTimeout.isConnectSlow())

        AdaptiveReadTimeout.onConnected(3_056)
        assertTrue(AdaptiveReadTimeout.isStretched())
        assertTrue(AdaptiveReadTimeout.isConnectSlow())
        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        source.open(SPEC)
        assertEquals(1, longSource.opens)

        now[0] += AdaptiveReadTimeout.KEEP_MS + 1
        assertFalse(AdaptiveReadTimeout.isStretched())
        assertFalse(AdaptiveReadTimeout.isConnectSlow())
    }

    @Test
    fun aTimeoutGivesTheLongLimitForAWhile() {
        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        shortSource.error = SocketTimeoutException("timeout")

        try {
            source.open(SPEC)
            fail("Timed out")
        } catch (e: IOException) {
            // As the request's
        }

        assertTrue(AdaptiveReadTimeout.isStretched())
        source.open(SPEC)
        source.close()
        assertEquals(1, longSource.opens)

        now[0] += AdaptiveReadTimeout.KEEP_MS + 1
        shortSource.error = null
        assertFalse(AdaptiveReadTimeout.isStretched())
        source.open(SPEC)
        source.close()
        // The first one timed out
        assertEquals(1, shortSource.opens)
    }

    /**
     * An answer at half the short limit or later: the path is slow, the long limit from now
     */
    @Test
    fun aSlowAnswerGivesTheLongLimit() {
        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        shortSource.openMs = 1_900
        source.open(SPEC)
        source.close()
        assertFalse(AdaptiveReadTimeout.isStretched())

        shortSource.openMs = 2_000
        source.open(SPEC)
        source.close()
        assertTrue(AdaptiveReadTimeout.isStretched())
    }

    /**
     * 6F45BBA7, 7GQ6ESED, 02RM5P3H: TLS handshakes to some googlevideo servers never finished, next to ones that connected in 61-493 ms.
     * Under the long limit each one cost 12 s (starts of 30-38 s, against 6.7-9.1 s under the short one on the same network). An OkHttp
     * call that timed out before its request was sent keeps the short limit; one that timed out waiting for its answer gives the long one.
     */
    @Test
    fun anOkHttpConnectOrHandshakeTimeoutKeepsTheShortLimit() {
        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        shortSource.error = SocketTimeoutException("timeout")
        shortSource.onOpen = Runnable { AdaptiveReadTimeout.onCallConnecting() }
        openFailing(source)
        assertFalse(AdaptiveReadTimeout.isStretched())

        shortSource.onOpen = Runnable {
            AdaptiveReadTimeout.onCallConnecting()
            AdaptiveReadTimeout.onRequestSent()
        }
        openFailing(source)
        assertTrue(AdaptiveReadTimeout.isStretched())
    }

    /**
     * A retry of the call on a new connection, after its request was sent on a pooled one that broke: its handshake's timeout keeps the
     * short limit
     */
    @Test
    fun aRetryOnANewConnectionThatTimesOutKeepsTheShortLimit() {
        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        shortSource.error = SocketTimeoutException("timeout")
        shortSource.onOpen = Runnable {
            AdaptiveReadTimeout.onCallConnecting()
            AdaptiveReadTimeout.onRequestSent()
            AdaptiveReadTimeout.onCallConnecting()
        }
        openFailing(source)
        assertFalse(AdaptiveReadTimeout.isStretched())
    }

    /**
     * The default engine tells nothing of its connects: its exception does. "connect timed out", or a read timeout thrown in the TLS
     * handshake (9SPH83NE: "connect and response 12083 ms, timed out" under the long limit), keep the short limit; a timeout waiting for
     * the headers gives the long one.
     */
    @Test
    fun theDefaultEnginesConnectOrHandshakeTimeoutKeepsTheShortLimit() {
        assertTrue(AdaptiveReadTimeout.isConnectionNotMade(SocketTimeoutException("connect timed out"), null))
        assertTrue(
            AdaptiveReadTimeout.isConnectionNotMade(
                SocketTimeoutException("failed to connect to /192.0.2.1 (port 443)"),
                null
            )
        )

        val handshake = SocketTimeoutException("Read timed out")
        handshake.stackTrace = arrayOf(
            StackTraceElement("com.android.org.conscrypt.NativeCrypto", "SSL_do_handshake", "NativeCrypto.java", -2),
            StackTraceElement("com.android.org.conscrypt.ConscryptFileDescriptorSocket", "startHandshake", "x.java", 1)
        )
        assertTrue(AdaptiveReadTimeout.isConnectionNotMade(IOException(handshake), null))

        val headers = SocketTimeoutException("Read timed out")
        headers.stackTrace = arrayOf(
            StackTraceElement("com.android.okhttp.internal.http.Http1xStream", "readResponse", "x.java", 1)
        )
        assertFalse(AdaptiveReadTimeout.isConnectionNotMade(headers, null))

        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        shortSource.error = SocketTimeoutException("connect timed out")
        openFailing(source)
        assertFalse(AdaptiveReadTimeout.isStretched())
    }

    /**
     * A body that times out: its connection was made, the long limit
     */
    @Test
    fun aBodyTimeoutGivesTheLongLimit() {
        val source = AdaptiveReadTimeout.wrap({ shortSource }, { longSource }, 4_000).createDataSource()
        source.open(SPEC)
        shortSource.readError = SocketTimeoutException("timeout")

        try {
            source.read(ByteArray(1), 0, 1)
            fail("Timed out")
        } catch (e: IOException) {
            // As the request's
        }

        assertTrue(AdaptiveReadTimeout.isStretched())
    }

    private fun openFailing(source: DataSource) {
        try {
            source.open(SPEC)
            fail("Timed out")
        } catch (e: IOException) {
            // As the request's
        }
    }

    /**
     * The SABR init retry waits twice the answers' median when that's longer than its shortest, 8 s at most
     */
    @Test
    fun theInitRetryGoesByTheAnswersTimes() {
        assertEquals(2_500L, AdaptiveReadTimeout.getInitRetryMs(2_500))

        val source = AdaptiveReadTimeout.wrap({ shortSource }, { shortSource }, 4_000).createDataSource()

        for (openMs in longArrayOf(600, 1_800, 2_200)) {
            shortSource.openMs = openMs
            source.open(SPEC)
            source.close()
        }

        assertEquals(3_600L, AdaptiveReadTimeout.getInitRetryMs(2_500))

        repeat(8) {
            shortSource.openMs = 9_000
            source.open(SPEC)
            source.close()
        }

        assertEquals(8_000L, AdaptiveReadTimeout.getInitRetryMs(2_500))
    }

    /**
     * Opens in the time given (the test's clock), or fails with the error given
     */
    private inner class FakeSource : DataSource {
        var error: IOException? = null
        var readError: IOException? = null
        var onOpen: Runnable? = null
        var openMs = 0L
        var opens = 0

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            now[0] += openMs

            // As Connections' listener tells it on the call's thread
            onOpen?.run()

            error?.let { throw it }

            opens++

            return C.LENGTH_UNSET.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            readError?.let { throw it }

            return C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = SPEC.uri

        override fun close() {
        }
    }

    private companion object {
        private val SPEC = DataSpec(Uri.parse("https://rr1---sn-test.googlevideo.com/videoplayback"))
    }
}
