package com.campsite1191.cove.playback.exoplayer.other

import androidx.media3.exoplayer.upstream.Loader
import java.io.IOException
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.Call
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A seek cancels the loads going on: a load blocked in an OkHttp socket read isn't woken by its thread's interrupt, only by its call's
 * cancel(). Before, it waited until the server answered or the read timed out (1.6-5 s for a rewind at a live stream's head).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CancelableCallsTest {
    @Test
    fun aCanceledLoadCancelsItsCall() {
        CancelableCalls.install()
        val calls = FakeCalls()
        val load = BlockedLoad(CancelableCalls(calls))
        val loader = Loader("test")
        loader.startLoading(load, NoCallback(), 0)
        assertTrue(load.inCall.await(2, TimeUnit.SECONDS))

        loader.cancelLoading()

        assertTrue("the load ended", load.ended.await(1, TimeUnit.SECONDS))
        assertEquals(1, calls.canceled.get())
        loader.release()
    }

    @Test
    fun aCallMadeOffALoadersThreadIsntCanceledWithALoad() {
        val calls = FakeCalls()

        CancelableCalls(calls).newCall(REQUEST)
        CancelableCalls.onLoadCanceled(Thread.currentThread())

        assertNull(CancelableCalls.getCall(Thread.currentThread()))
        assertEquals(0, calls.canceled.get())
    }

    /**
     * Its call blocks as a socket read does: an interrupt doesn't end it, its call's cancel() does (or it gives up after 5 s)
     */
    private class BlockedLoad(private val factory: Call.Factory) : Loader.Loadable {
        val inCall = CountDownLatch(1)
        val ended = CountDownLatch(1)

        override fun cancelLoad() {
        }

        override fun load() {
            try {
                val call = Proxy.getInvocationHandler(factory.newCall(REQUEST)) as FakeCall
                inCall.countDown()
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)

                while (call.canceled.count > 0 && System.nanoTime() < deadline) {
                    try {
                        call.canceled.await(10, TimeUnit.MILLISECONDS)
                    } catch (e: InterruptedException) {
                        // a socket read ignores it (and keeps the flag Media3's loader set, which the watcher polls)
                        Thread.currentThread().interrupt()
                    }
                }

                throw IOException(if (call.canceled.count == 0L) "Canceled" else "timeout")
            } finally {
                ended.countDown()
            }
        }
    }

    private class FakeCalls : Call.Factory {
        val canceled = AtomicInteger()

        override fun newCall(request: Request): Call {
            val handler = FakeCall(this)
            return Proxy.newProxyInstance(Call::class.java.classLoader, arrayOf<Class<*>>(Call::class.java), handler) as Call
        }
    }

    private class FakeCall(private val calls: FakeCalls) : InvocationHandler {
        val canceled = CountDownLatch(1)

        override fun invoke(proxy: Any, method: Method, args: Array<out Any?>?): Any? =
            when (method.name) {
                "cancel" -> {
                    calls.canceled.incrementAndGet()
                    canceled.countDown()
                    null
                }
                "isCanceled" -> canceled.count == 0L
                "request" -> REQUEST
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.get(0)
                else -> null
            }
    }

    private class NoCallback : Loader.Callback<BlockedLoad> {
        override fun onLoadCompleted(loadable: BlockedLoad, elapsedRealtimeMs: Long, loadDurationMs: Long) {
        }

        override fun onLoadCanceled(loadable: BlockedLoad, elapsedRealtimeMs: Long, loadDurationMs: Long, released: Boolean) {
        }

        override fun onLoadError(
            loadable: BlockedLoad,
            elapsedRealtimeMs: Long,
            loadDurationMs: Long,
            error: IOException,
            errorCount: Int
        ): Loader.LoadErrorAction = Loader.DONT_RETRY
    }

    companion object {
        private val REQUEST = Request.Builder().url("https://rr1---sn-test.googlevideo.com/videoplayback").build()
    }
}
