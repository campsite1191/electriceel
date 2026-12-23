package com.campsite1191.cove.util.coroutines

import com.campsite1191.cove.util.okhttp.interceptors.RequestScopeInterceptor
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A server that takes the request and never answers: the call waits on the response, like one stalled on a connect.<br></br>
 * On the JVM interrupting the thread closes its socket too (Android's doesn't), so the call is checked as well.
 */
@RunWith(RobolectricTestRunner::class)
class CoroutinesCancelTest {
    private lateinit var mServer: ServerSocket
    private val mRequestRead = CountDownLatch(1)
    private val mClientClosed = CountDownLatch(1)

    @Before
    fun setUp() {
        mServer = ServerSocket(0, 1, InetAddress.getLoopbackAddress())

        val server = Thread {
            try {
                mServer.accept().use { socket ->
                    val input = socket.getInputStream()
                    val buffer = ByteArray(4096)

                    if (input.read(buffer) > 0) {
                        mRequestRead.countDown()
                    }

                    // Until the client closes the connection
                    while (input.read(buffer) != -1) {
                        // NOP
                    }

                    mClientClosed.countDown()
                }
            } catch (e: IOException) {
                mClientClosed.countDown()
            }
        }
        server.isDaemon = true
        server.start()
    }

    @After
    fun tearDown() {
        mServer.close()
    }

    @Test
    fun cancelCancelsTheRunningRequest() {
        val client = OkHttpClient.Builder()
            .addInterceptor(RequestScopeInterceptor())
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url("http://127.0.0.1:" + mServer.localPort + "/").build()
        val call = AtomicReference<Call>()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val action: Job = scope.launch {
            Coroutines.fromCallable {
                call.set(client.newCall(request))

                call.get().execute().use { response -> response.code }
            }.collect { }
        }

        assertTrue("The request didn't reach the server", mRequestRead.await(10, TimeUnit.SECONDS))

        action.cancel()

        assertTrue("The cancel didn't cancel the call", call.get().isCanceled())
        // Otherwise the call holds its thread until the read timeout
        assertTrue("The cancel didn't close the connection", mClientClosed.await(3, TimeUnit.SECONDS))
    }
}
