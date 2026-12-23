package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.media.sabr.SabrChunkSource
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A DASH init chunk that doesn't answer soon is asked for again on another connection, the first answer read (F0SVV9N8: 4 s waits
 * for a 3 KB init chunk the retry got in 95-298 ms). See HedgedDataSource.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class HedgedDataSourceTest {
    private val made = ArrayList<FakeSource>()
    private val planned = ArrayList<FakeSource>()

    @Test
    fun aMediaChunkIsAskedForOnce() {
        willAnswerAfter(500, 500_000)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)

        assertEquals(500_000L, source.open(MEDIA))

        assertEquals(1, made.size)
    }

    @Test
    fun anInitChunkAnsweredSoonIsAskedForOnce() {
        willAnswerAfter(0, 3_000)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)

        assertEquals(3_000L, source.open(INIT))

        assertEquals(1, made.size)
    }

    @Test
    fun anInitChunkThatHangsIsAskedForAgainAndTheFirstAnswerIsRead() {
        val hung = willAnswerAfter(5_000, 3_000)
        val again = willAnswerAfter(0, 3_000)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)

        val startMs = System.currentTimeMillis()
        source.open(INIT)
        assertTrue(System.currentTimeMillis() - startMs < 2_000)

        val buffer = ByteArray(16)
        source.read(buffer, 0, buffer.size)
        assertEquals(1, again.reads)
        assertEquals(0, hung.reads)

        source.close()
        assertTrue(again.isClosed)
    }

    /**
     * The first, still opening, closes itself when it ends; the next request goes to another source than it
     */
    @Test
    fun theFirstStillOpeningIsClosedWhenItEndsAndNotUsedAgain() {
        val release = CountDownLatch(1)
        val hung = willAnswerOn(release, 3_000)
        willAnswerAfter(0, 3_000)
        val nextSource = willAnswerAfter(0, 500_000)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)

        source.open(INIT)
        source.close()
        source.open(MEDIA)

        assertEquals(1, nextSource.opens)

        release.countDown()
        assertTrue(hung.closed.await(2, TimeUnit.SECONDS))
    }

    /**
     * An answer that's an error (e.g. a 403) comes back at once: not asked again
     */
    @Test
    fun aFastFailureIsntAskedForAgain() {
        willFailAfter(0)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)

        try {
            source.open(INIT)
            fail()
        } catch (e: InvalidResponseCodeException) {
            assertEquals(403, e.responseCode)
        }

        assertEquals(1, made.size)
    }

    @Test
    fun bothFailingGivesTheFirstsError() {
        val first = willFailAfter(200)
        willFailAfter(0)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)

        try {
            source.open(INIT)
            fail()
        } catch (e: InvalidResponseCodeException) {
            assertSame(first.error, e)
        }
    }

    /**
     * The one asked again isn't counted by the listeners (e.g. the bandwidth meter): the first request's are
     */
    @Test
    fun theListenersAreTheFirstRequestsOnly() {
        val hung = willAnswerAfter(5_000, 3_000)
        val again = willAnswerAfter(0, 3_000)
        val source = HedgedDataSource.create(DataSource.Factory { next() }, HEDGE_MS)
        source.addTransferListener(object : TransferListener {
            override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            }

            override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            }

            override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            }

            override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            }
        })

        source.open(INIT)

        assertEquals(1, hung.listeners)
        assertEquals(0, again.listeners)
    }

    private fun next(): DataSource {
        val source = if (planned.isEmpty()) FakeSource(0, 0, null, null) else planned.removeAt(0)
        made.add(source)

        return source
    }

    private fun willAnswerAfter(delayMs: Long, length: Long): FakeSource {
        val source = FakeSource(delayMs, length, null, null)
        planned.add(source)

        return source
    }

    private fun willAnswerOn(release: CountDownLatch, length: Long): FakeSource {
        val source = FakeSource(0, length, null, release)
        planned.add(source)

        return source
    }

    private fun willFailAfter(delayMs: Long): FakeSource {
        val source = FakeSource(
            delayMs,
            0,
            InvalidResponseCodeException(403, null, null, emptyMap(), INIT, byteArrayOf()),
            null
        )
        planned.add(source)

        return source
    }

    private class FakeSource(
        private val delayMs: Long,
        private val length: Long,
        val error: IOException?,
        private val release: CountDownLatch?
    ) : DataSource {
        val closed = CountDownLatch(1)

        @Volatile var opens = 0

        @Volatile var reads = 0

        @Volatile var listeners = 0

        @Volatile var isClosed = false

        override fun addTransferListener(transferListener: TransferListener) {
            listeners++
        }

        override fun open(dataSpec: DataSpec): Long {
            opens++

            try {
                if (release != null) {
                    release.await()
                } else {
                    Thread.sleep(delayMs)
                }
            } catch (e: InterruptedException) {
                throw IOException(e)
            }

            if (error != null) {
                throw error
            }

            return length
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            reads++
            return readLength
        }

        override fun getUri(): Uri? = INIT.uri

        override fun getResponseHeaders(): Map<String, List<String>> = emptyMap()

        override fun close() {
            isClosed = true
            closed.countDown()
        }
    }

    private companion object {
        private const val HEDGE_MS = 50L
        private val INIT = DataSpec.Builder()
            .setUri(Uri.parse("https://rr1---sn-test.googlevideo.com/videoplayback"))
            .setPosition(0)
            .setLength(3_000)
            .setFlags(SabrChunkSource.FLAG_INITIALIZATION)
            .build()
        private val MEDIA = DataSpec.Builder()
            .setUri(Uri.parse("https://rr1---sn-test.googlevideo.com/videoplayback"))
            .setPosition(3_000)
            .setLength(500_000)
            .build()
    }
}
