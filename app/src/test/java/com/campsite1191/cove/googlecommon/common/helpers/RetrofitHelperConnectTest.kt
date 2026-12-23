package com.campsite1191.cove.media.googlecommon.common.helpers

import java.io.IOException
import java.lang.reflect.Proxy
import java.net.ConnectException
import java.net.SocketTimeoutException
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Call
import retrofit2.Response

/**
 * A request that couldn't connect gets no response from getResponse, as one with no answer: the refusal is kept for the client's
 * attempt (see VideoInfoService#toAttempt), which read it as a null_response before
 */
class RetrofitHelperConnectTest {
    @Before
    fun setUp() {
        RetrofitHelper.takeNoAnswerReason()
    }

    @Test
    fun aRefusedRequestKeepsItsException() {
        val refused = ConnectException("ECONNREFUSED")

        assertNull(RetrofitHelper.getResponse(failingCall(refused)))
        assertSame(refused, RetrofitHelper.takeConnectException())
        // Taken once
        assertNull(RetrofitHelper.takeConnectException())
    }

    /**
     * The next request is its own: one that failed otherwise (thrown) leaves none
     */
    @Test
    fun theNextRequestForgetsIt() {
        RetrofitHelper.getResponse(failingCall(ConnectException("ECONNREFUSED")))

        try {
            RetrofitHelper.getResponse(failingCall(SocketTimeoutException("timeout")))
            fail("a timeout is thrown")
        } catch (e: IllegalStateException) {
            // As before
        }

        assertNull(RetrofitHelper.takeConnectException())
    }

    /**
     * Why get had nothing to read (YouTube's /next behind a proxy, electriceel#157), and from which host: the HTTP code, a refused
     * connection (as ConnectionErrors says it), or an empty answer, each taken once. The host lets the user, and a report, see which
     * server failed.
     */
    @Test
    fun theReasonOfNoAnswerIsTheCodeTheRefusalOrAnEmptyAnswerWithItsHost() {
        assertNull(RetrofitHelper.get(answeringCall(Response.error(ResponseBody.create(null, ""), raw(429)))))
        assertEquals("HTTP 429 (www.youtube.com)", RetrofitHelper.takeNoAnswerReason())

        assertNull(RetrofitHelper.get(failingCall(ConnectException("ECONNREFUSED"))))
        assertEquals("refused (www.youtube.com)", RetrofitHelper.takeNoAnswerReason())
        assertNull(RetrofitHelper.takeConnectException())

        assertNull(RetrofitHelper.get(answeringCall(Response.success(null, raw(200)))))
        assertEquals("empty answer (www.youtube.com)", RetrofitHelper.takeNoAnswerReason())
        assertEquals("taken once", "empty answer", RetrofitHelper.takeNoAnswerReason())
    }

    /**
     * A success after an HTTP error is its own: the code isn't kept for it
     */
    @Test
    fun aSuccessForgetsTheCodeBeforeIt() {
        RetrofitHelper.get(answeringCall(Response.error(ResponseBody.create(null, ""), raw(403))))

        assertEquals("answer", RetrofitHelper.get(answeringCall(Response.success("answer", raw(200)))))
        assertEquals("empty answer (www.youtube.com)", RetrofitHelper.takeNoAnswerReason())
    }

    /**
     * A failure thrown names the request's URL, as OkHttpManager's do: what the user is told names the host (see
     * ConnectionErrors#describeWithHost). Not its query (keys, ids).
     */
    @Test
    fun aFailureThrownNamesItsUrlWithoutTheQuery() {
        try {
            RetrofitHelper.getResponse(failingCall(SocketTimeoutException("timeout")))
            fail("a timeout is thrown")
        } catch (e: IllegalStateException) {
            assertTrue(e.message, e.message!!.endsWith(", request to https://www.youtube.com/youtubei/v1/next"))
            assertEquals("timed out (www.youtube.com)", ConnectionErrors.describeWithHost(e))
        }
    }

    /**
     * An edit that failed says why and from which host: "Can't connect to the server" and "Unknown 500 error" named neither
     */
    @Test
    fun anEditsFailureSaysWhyAndFromWhere() {
        try {
            RetrofitHelper.getWithErrorsStrict(failingCall(ConnectException("ECONNREFUSED")))
            fail("a refused edit is thrown")
        } catch (e: IllegalStateException) {
            assertEquals("refused (www.youtube.com)", e.message)
        }

        try {
            RetrofitHelper.getWithErrorsStrict(answeringCall(Response.error(ResponseBody.create(null, ""), raw(500))))
            fail("an edit the server failed is thrown")
        } catch (e: IllegalStateException) {
            assertEquals("HTTP 500 (www.youtube.com)", e.message)
        }
    }

    /**
     * A source that gives nothing says why only when its request failed (see Coroutines#NULL_RESULT): an empty answer is an empty result
     */
    @Test
    fun aFailureReasonIsOnlyOfARequestThatFailed() {
        RetrofitHelper.get(answeringCall(Response.success(null, raw(200))))
        assertNull(RetrofitHelper.takeFailureReason())

        RetrofitHelper.get(answeringCall(Response.error(ResponseBody.create(null, ""), raw(429))))
        assertEquals("HTTP 429 (www.youtube.com)", RetrofitHelper.takeFailureReason())
        assertNull("taken once", RetrofitHelper.takeFailureReason())
    }

    private fun raw(code: Int): okhttp3.Response {
        return okhttp3.Response.Builder().request(Request.Builder().url(NEXT_URL).build()).protocol(Protocol.HTTP_1_1)
            .code(code).message("").build()
    }

    @Suppress("UNCHECKED_CAST")
    private fun answeringCall(response: Response<String>): Call<String> {
        return Proxy.newProxyInstance(
            Call::class.java.classLoader, arrayOf<Class<*>>(Call::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "execute" -> response
                "request" -> Request.Builder().url(NEXT_URL).build()
                else -> null
            }
        } as Call<String>
    }

    @Suppress("UNCHECKED_CAST")
    private fun failingCall(error: IOException): Call<String> {
        return Proxy.newProxyInstance(
            Call::class.java.classLoader, arrayOf<Class<*>>(Call::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "execute" -> throw error
                "request" -> Request.Builder().url(NEXT_URL).build()
                else -> null
            }
        } as Call<String>
    }

    private companion object {
        private const val NEXT_URL = "https://www.youtube.com/youtubei/v1/next?key=secret&prettyPrint=false"
    }
}
