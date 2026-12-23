package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.media.sabr.GoogleVideoHosts
import com.campsite1191.cove.media.sabr.SabrChunkSource
import com.campsite1191.cove.media.sabr.SabrNextHost
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * A SABR init request's first try is answered once its first bytes come, not its headers: 98JSRGK2 H99ONpx4W68 had its headers in 13 ms
 * and its body held 8 s ("then 8.0 s for 0 KB") on Cronet's HTTP/3, and the try that cut short only an open that hung waited it out.
 */
    private val BODY = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
    private val INIT = DataSpec.Builder()
        .setUri(Uri.parse("https://rr1---sn-test.googlevideo.com/videoplayback"))
        .setHttpMethod(DataSpec.HTTP_METHOD_POST)
        .setHttpBody(byteArrayOf(0))
        .setPosition(0)
        .setLength(C.LENGTH_UNSET.toLong())
        .setFlags(SabrChunkSource.FLAG_INITIALIZATION)
        .build()
    private val AFTER_SEEK = DataSpec.Builder()
        .setUri(Uri.parse("https://rr1---sn-test.googlevideo.com/videoplayback"))
        .setHttpMethod(DataSpec.HTTP_METHOD_POST)
        .setHttpBody(byteArrayOf(0))
        .setPosition(0)
        .setLength(C.LENGTH_UNSET.toLong())
        .setFlags(SabrChunkSource.FLAG_AFTER_SEEK)
        .build()

    /**
     * The request's URL on the stream's next host (see SabrNextHost#moveToNextHost)
     */
    private const val NEXT_URL = "https://rr2---sn-next.googlevideo.com/videoplayback?rn=2"

    /**
     * Seconds a step of another thread is waited for: only a failing test waits them out
     */
    private const val WAIT_S = 5L

/**
 * Throws a checked exception the method doesn't declare, as Kotlin code may
 */
@Suppress("UNCHECKED_CAST")
private fun <T : Throwable> throwUndeclared(e: Throwable) {
    throw e as T
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SabrInitRetryDataSourceTest {
    /**
     * Each source left hanging is released after the test: its open ends, and the pool's thread with it
     */
    private val mHung: MutableList<HungSource> = ArrayList()

    @Before
    fun setUp() {
        SabrInitRetryDataSource.resetCutsOff()
        GoogleVideoHosts.clearFailedNetworks()
    }

    @After
    fun tearDown() {
        for (hung in mHung) {
            hung.release()
        }

        GoogleVideoHosts.clearFailedNetworks()
    }

    @Test
    fun aBodyHeldAfterItsHeadersIsSentAgain() {
        val held = FakeSource(true)
        val answering = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(held, answering), 200)

        source.open(INIT)

        assertArrayEquals(BODY, readAll(source))
        assertEquals(1, answering.mOpens)
        source.close()
        held.release()
    }

    @Test
    fun aBodyThatComesIsReadWhole() {
        val answering = FakeSource(false)
        val unused = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(answering, unused), 2_000)

        source.open(INIT)

        // A read smaller than what was read ahead: the rest after it
        val buffer = ByteArray(3)
        assertEquals(3, source.read(buffer, 0, 3))
        assertArrayEquals(byteArrayOf(1, 2, 3), buffer)
        val rest = ByteArrayOutputStream()
        rest.write(buffer, 0, 3)
        rest.write(readAll(source))
        assertArrayEquals(BODY, rest.toByteArray())
        assertEquals(0, unused.mOpens)
        source.close()
    }

    /**
     * A first try with no headers (no connection, or one stuck in TLS) is sent again on the stream's next host, the same request
     * otherwise: on the same host it hung as the first did (GCGHXXNM lU4CBJN8QJc and F9roB6vIFBw: server 1 dead, server 2 answered in
     * 92-137 ms)
     */
    @Test
    fun anInitWithNoHeadersIsSentAgainOnTheNextHost() {
        val answering = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(hung(true), answering), 200)
        val moves = ArrayList<String>()
        (source as SabrNextHost.Receiver).setNextHost(object : SabrNextHost {
            override fun moveToNextHost(unansweredUrl: String): String {
                moves.add(unansweredUrl)
                return NEXT_URL
            }
        })

        source.open(INIT)

        assertEquals(Collections.singletonList(INIT.uri.toString()), moves)
        val sent = answering.mOpenedSpec!!
        assertEquals(Uri.parse(NEXT_URL), sent.uri)
        assertEquals(DataSpec.HTTP_METHOD_POST, sent.httpMethod)
        assertArrayEquals(INIT.httpBody, sent.httpBody)
        assertTrue(sent.isFlagSet(SabrChunkSource.FLAG_INITIALIZATION))
        assertArrayEquals(BODY, readAll(source))
        source.close()
    }

    /**
     * A first try whose headers came, its body held, is sent again on the next host too: the same host held the try after it as well
     * (ZDE2XT95 wHkQTZDTu3A, BPK85E69 phSAiVI8BNY). Sent again where it was: one with no headers whose stream didn't move (offline, no
     * other host, see DefaultSabrChunkSource#moveToNextHost) or couldn't.
     */
    @Test
    fun aTryWithItsBodyHeldIsSentAgainOnTheNextHostAndWhereItWasWhenTheStreamDidntMove() {
        val held = FakeSource(true)
        val nextHost = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(held, nextHost), 200)
        val moves = ArrayList<String>()
        (source as SabrNextHost.Receiver).setNextHost(object : SabrNextHost {
            override fun moveToNextHost(unansweredUrl: String): String {
                moves.add(unansweredUrl)
                return NEXT_URL
            }
        })

        source.open(INIT)

        assertEquals(Collections.singletonList(INIT.uri.toString()), moves)
        assertEquals(Uri.parse(NEXT_URL), nextHost.mOpenedSpec!!.uri)
        source.close()
        held.release()

        val noMoves = arrayOf(
            object : SabrNextHost {
                override fun moveToNextHost(unansweredUrl: String): String? = null
            },
            object : SabrNextHost {
                override fun moveToNextHost(unansweredUrl: String): String? = throw IllegalStateException("No manifest")
            }
        )

        for (noMove in noMoves) {
            val again = FakeSource(false)
            val unmoved = SabrInitRetryDataSource.create(factory(hung(true), again), 200)
            (unmoved as SabrNextHost.Receiver).setNextHost(noMove)

            unmoved.open(INIT)

            assertEquals(INIT.uri, again.mOpenedSpec!!.uri)
            assertArrayEquals(BODY, readAll(unmoved))
            unmoved.close()
        }
    }

    /**
     * The first media request after a seek is sent again the same way when its headers don't come: the playback waits for it as a start
     * waits for its init (Q3MW53RV #1: both loads after a seek unopened for 6.8 s and 9.6 s, the stall called 21 s in)
     */
    @Test
    fun theFirstMediaRequestAfterASeekWithNoHeadersIsSentAgainOnTheNextHost() {
        val answering = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(hung(true), answering), 200)
        (source as SabrNextHost.Receiver).setNextHost(object : SabrNextHost {
            override fun moveToNextHost(unansweredUrl: String): String = NEXT_URL
        })

        source.open(AFTER_SEEK)

        assertEquals(Uri.parse(NEXT_URL), answering.mOpenedSpec!!.uri)
        assertTrue(answering.mOpenedSpec!!.isFlagSet(SabrChunkSource.FLAG_AFTER_SEEK))
        assertArrayEquals(BODY, readAll(source))
        source.close()
    }

    /**
     * 8JH4YXGS fnM715jBiUg: a start's first audio and video chunks had their headers in 12-21 ms on HTTP/3, then "4.0 s for 0 KB", and
     * the start never played. As an init's, its answer is its first bytes: a body held is sent again, on a try of its own.
     */
    @Test
    fun theFirstMediaRequestWithItsBodyHeldIsSentAgain() {
        val bodyHeld = FakeSource(true)
        val answering = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(bodyHeld, answering), 200)

        try {
            source.open(AFTER_SEEK)

            assertEquals(1, bodyHeld.mOpens)
            assertNotSame(Thread.currentThread(), bodyHeld.mOpenThread)
            assertEquals(1, answering.mOpens)
            assertArrayEquals(BODY, readAll(source))
            source.close()
        } finally {
            bodyHeld.release()
        }
    }

    /**
     * Its first bytes in time: read whole from the first try, as an init's
     */
    @Test
    fun theFirstMediaRequestWhoseBodyComesIsReadWhole() {
        val answering = FakeSource(false)
        val unused = FakeSource(false)
        val source = SabrInitRetryDataSource.create(factory(answering, unused), 200)

        source.open(AFTER_SEEK)

        assertArrayEquals(BODY, readAll(source))
        assertEquals(0, unused.mOpens)
        source.close()
    }

    /**
     * A first try moved off its host that answered after all, before the try sent again did: the host answers, slowly. The move marked
     * its network failed (see SabrCdnSelector#maybeAdvance): it's skipped no more by the next playbacks of this run.
     */
    @Test
    fun aHostMovedOffThatAnsweredFirstIsntSkipped() {
        val slow = hung(true)
        val nextHost = hung(true)
        val source = SabrInitRetryDataSource.create(factory(slow, nextHost), 200)
        (source as SabrNextHost.Receiver).setNextHost(object : SabrNextHost {
            override fun moveToNextHost(unansweredUrl: String): String = NEXT_URL
        })
        GoogleVideoHosts.markNetworkFailed(INIT.uri.toString())
        // Asked once, at the first mark, check or clear after it's set: here the clear's, under the lock that the check below waits on
        val cleared = CountDownLatch(1)
        GoogleVideoHosts.setStore(object : GoogleVideoHosts.Store {
            override fun onNetworkFailed(network: String) {
            }

            override val failedAgoMs: Map<String, Long>
                get() {
                    cleared.countDown()
                    return Collections.emptyMap()
                }
        })
        val load = Load(source, INIT)
        load.start()
        assertTrue(nextHost.mOpening.await(WAIT_S, TimeUnit.SECONDS))
        assertEquals(Uri.parse(NEXT_URL), nextHost.mOpenedSpec!!.uri)

        slow.release()

        assertTrue(cleared.await(WAIT_S, TimeUnit.SECONDS))
        assertFalse(GoogleVideoHosts.isNetworkFailed(INIT.uri.toString()))
        nextHost.release()
        assertNull(load.end())
    }

    /**
     * The load cancelled while its first try waits (e.g. a seek, the loader interrupts its thread): the try's open is interrupted too.
     * Cronet's waits for its connection otherwise, holding its request and the pool's thread till the connect timeout, and no call
     * cancel reaches it as OkHttp's (see CancelableCalls).
     */
    @Test
    fun aLoadCancelledWhileItsFirstTryWaitsInterruptsIt() {
        val unanswered = hung(true)
        val source = SabrInitRetryDataSource.create(factory(unanswered, FakeSource(false)), 10_000)
        val load = Load(source, INIT)
        load.start()
        assertTrue(unanswered.mOpening.await(WAIT_S, TimeUnit.SECONDS))

        load.interrupt()

        assertTrue(load.end() is InterruptedIOException)
        assertTrue(unanswered.mInterrupted.await(WAIT_S, TimeUnit.SECONDS))
    }

    /**
     * Cancelled while the try sent again opens: the first try's open, still waiting, is interrupted as well
     */
    @Test
    fun aLoadCancelledWhileItsSecondTryOpensInterruptsTheFirst() {
        val first = hung(true)
        val second = hung(true)
        val source = SabrInitRetryDataSource.create(factory(first, second), 200)
        val load = Load(source, INIT)
        load.start()
        assertTrue(second.mOpening.await(WAIT_S, TimeUnit.SECONDS))

        load.interrupt()

        assertTrue(load.end() is InterruptedIOException)
        assertEquals(0, second.mInterrupted.count)
        assertTrue(first.mInterrupted.await(WAIT_S, TimeUnit.SECONDS))
    }

    /**
     * A first try that ended while the try sent again opened, and the load cancelled then: it was closed when it ended, and the cancel
     * doesn't close it again (see Attempt#abandon)
     */
    @Test
    fun aFirstTryThatEndedIsClosedOnceWhenTheLoadIsCancelled() {
        val first = hung(false)
        val second = hung(true)
        val source = SabrInitRetryDataSource.create(factory(first, second), 200)
        val load = Load(source, INIT)
        load.start()
        assertTrue(second.mOpening.await(WAIT_S, TimeUnit.SECONDS))
        first.release()
        assertTrue(first.mClosed.await(WAIT_S, TimeUnit.SECONDS))

        load.interrupt()

        assertTrue(load.end() is InterruptedIOException)
        assertEquals(1, first.mCloses.get())
    }

    /**
     * OkHttp's open interrupted by the cancel throws InterruptedException, though no Java open declares it (its Kotlin declares
     * none): the first try ends as an interrupted open, closed as abandoned, and the pool's thread lives. 9M7RCJD9 #1: it escaped
     * Attempt#run and ended the app.
     */
    @Test
    fun anUndeclaredInterruptOfTheFirstTryDoesntEscapeItsThread() {
        val uncaught: MutableList<Throwable> = Collections.synchronizedList(ArrayList())
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(Thread.UncaughtExceptionHandler { _, e -> uncaught.add(e) })

        try {
            val unanswered = hung(true)
            unanswered.mIsUndeclaredInterrupt = true
            val source = SabrInitRetryDataSource.create(factory(unanswered, FakeSource(false)), 10_000)
            val load = Load(source, INIT)
            load.start()
            assertTrue(unanswered.mOpening.await(WAIT_S, TimeUnit.SECONDS))

            load.interrupt()

            assertTrue(load.end() is InterruptedIOException)
            assertTrue(unanswered.mInterrupted.await(WAIT_S, TimeUnit.SECONDS))
            assertTrue("Closed as abandoned", unanswered.mClosed.await(WAIT_S, TimeUnit.SECONDS))
            assertEquals(Collections.emptyList<Throwable>(), uncaught)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }

    /**
     * Its sources, one for each the data source makes, in order
     */
    private fun factory(vararg sources: DataSource): DataSource.Factory {
        val left = Collections.synchronizedList(ArrayList(sources.toList()))
        return DataSource.Factory { left.removeAt(0) }
    }

    /**
     * @param isAnswering when released: its headers then its body come, else its open fails
     */
    private fun hung(isAnswering: Boolean): HungSource {
        val hung = HungSource(isAnswering)
        mHung.add(hung)
        return hung
    }

    private fun readAll(source: DataSource): ByteArray {
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(4)
        var read = source.read(buffer, 0, buffer.size)

        while (read != C.RESULT_END_OF_INPUT) {
            result.write(buffer, 0, read)
            read = source.read(buffer, 0, buffer.size)
        }

        return result.toByteArray()
    }

    /**
     * Its headers come at once; its body is BODY, or held till it's released
     */
    private class FakeSource(private val mIsHeld: Boolean) : DataSource {
        private val mRelease = CountDownLatch(1)

        @Volatile
        var mOpens = 0

        @Volatile
        var mOpenedSpec: DataSpec? = null

        @Volatile
        var mOpenThread: Thread? = null

        private var mPosition = 0

        fun release() {
            mRelease.countDown()
        }

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            mOpens++
            mOpenedSpec = dataSpec
            mOpenThread = Thread.currentThread()
            mPosition = 0
            return C.LENGTH_UNSET.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            if (mIsHeld) {
                try {
                    mRelease.await(10, TimeUnit.SECONDS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }

                throw IOException("Held, then closed")
            }

            if (mPosition >= BODY.size) {
                return C.RESULT_END_OF_INPUT
            }

            val length = minOf(readLength, BODY.size - mPosition)
            System.arraycopy(BODY, mPosition, buffer, offset, length)
            mPosition += length

            return length
        }

        override fun getUri(): Uri? = INIT.uri

        override fun getResponseHeaders(): Map<String, List<String>> = Collections.emptyMap()

        override fun close() {
        }
    }

    /**
     * No headers till it's released, as a host that doesn't answer: then they come and its body is BODY, or its open fails. Its open
     * interrupted throws an InterruptedIOException with the thread's interrupt kept, as Cronet's does (see CronetDataSource#open).
     */
    private class HungSource(private val mIsAnswering: Boolean) : DataSource {
        private val mRelease = CountDownLatch(1)
        val mOpening = CountDownLatch(1)
        val mInterrupted = CountDownLatch(1)
        val mClosed = CountDownLatch(1)
        val mCloses = AtomicInteger()

        @Volatile
        var mOpenedSpec: DataSpec? = null

        private var mPosition = 0

        /**
         * Its open interrupted throws the InterruptedException, undeclared, as OkHttp's Kotlin does
         */
        @Volatile
        var mIsUndeclaredInterrupt = false

        fun release() {
            mRelease.countDown()
        }

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            mOpenedSpec = dataSpec
            mOpening.countDown()

            try {
                if (!mRelease.await(10, TimeUnit.SECONDS)) {
                    throw IOException("Never answered")
                }
            } catch (e: InterruptedException) {
                mInterrupted.countDown()

                if (mIsUndeclaredInterrupt) {
                    // As OkHttp's FastFallbackExchangeFinder#awaitTcpConnect: the InterruptedException itself
                    throwUndeclared<RuntimeException>(e)
                }

                Thread.currentThread().interrupt()
                throw InterruptedIOException("Interrupted while opening")
            }

            if (!mIsAnswering) {
                throw IOException("Released, then failed")
            }

            mPosition = 0
            return C.LENGTH_UNSET.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            if (mPosition >= BODY.size) {
                return C.RESULT_END_OF_INPUT
            }

            val length = minOf(readLength, BODY.size - mPosition)
            System.arraycopy(BODY, mPosition, buffer, offset, length)
            mPosition += length

            return length
        }

        override fun getUri(): Uri? = mOpenedSpec?.uri

        override fun getResponseHeaders(): Map<String, List<String>> = Collections.emptyMap()

        override fun close() {
            mCloses.incrementAndGet()
            mClosed.countDown()
        }
    }

    /**
     * The load's thread: its open, cancelled by an interrupt as the loader cancels a load (see Loader#cancelLoading)
     */
    private class Load(private val mSource: DataSource, private val mDataSpec: DataSpec) : Thread("Load") {
        @Volatile
        private var mError: Exception? = null

        override fun run() {
            try {
                mSource.open(mDataSpec)
            } catch (e: IOException) {
                mError = e
            } catch (e: RuntimeException) {
                mError = e
            }
        }

        /**
         * @return what its open threw, null for none
         */
        fun end(): Exception? {
            join(TimeUnit.SECONDS.toMillis(WAIT_S))
            assertFalse("Its open ended", isAlive)

            return mError
        }
    }


}
