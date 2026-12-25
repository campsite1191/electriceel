package com.campsite1191.cove.media.googlecommon.common.helpers

import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.util.coroutines.Coroutines
import java.lang.reflect.Proxy
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Call
import retrofit2.Response

/**
 * The errors of requests say why and from which host (electriceel#157: a proxy refused YouTube's /next, and the end of each video
 * waited for it, saying "fromNullable result is null" to no one). Under Robolectric: the server's errors are logged, and Coroutines's
 * sources deliver on the main thread.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class RetrofitHelperErrorsTest {
    @Before
    fun setUp() {
        RetrofitHelper.takeNoAnswerReason()
    }

    /**
     * A source whose request the server refused says why and from where after Coroutines#NULL_RESULT, which the code that tells an
     * empty result by it still matches
     */
    @Test
    fun aSourceWhoseRequestWasRefusedSaysWhyAfterTheNullResult() {
        val error = TestFlows.awaitError(
            TestFlows.fromNullable<String> {
                RetrofitHelper.get(answeringCall(Response.error<String>("".toResponseBody(), raw(429))))
                null
            }
        )

        assertEquals(Coroutines.NULL_RESULT + ": HTTP 429 (www.youtube.com)", error.message)
    }

    /**
     * Nothing failed (an answer with nothing in it): the null result says nothing more, as before
     */
    @Test
    fun anEmptyAnswerIsAPlainNullResult() {
        val error = TestFlows.awaitError(
            TestFlows.fromNullable<String> {
                RetrofitHelper.get(answeringCall(Response.success<String>(null, raw(200))))
                null
            }
        )

        assertEquals(Coroutines.NULL_RESULT, error.message)
    }

    /**
     * The server's error of a request whose errors are read (see RetrofitHelper#getWithErrors): its text, then the host. The text stays
     * first: the code that goes by it matches its start (e.g. "AuthError", PlaylistServiceWrapper's).
     */
    @Test
    fun aServersErrorKeepsItsTextAndNamesTheHost() {
        try {
            RetrofitHelper.getWithErrors(
                answeringCall(
                    Response.error<String>(
                        "{\"error\":{\"code\":403,\"message\":\"The caller does not have permission\"}}".toResponseBody(),
                        raw(403)
                    )
                )
            )
            fail("a refused request is thrown")
        } catch (e: IllegalStateException) {
            assertEquals("ErrorResponse: The caller does not have permission (www.youtube.com)", e.message)
        }

        try {
            RetrofitHelper.getWithErrors(answeringCall(Response.error<String>("".toResponseBody(), raw(401))))
            fail("an unauthorized request is thrown")
        } catch (e: com.campsite1191.cove.model.errors.ApiHttpException) {
            assertEquals("HTTP 401 (www.youtube.com)", e.message)
            assertEquals(401, e.statusCode)
            assertEquals("www.youtube.com", e.host)
            org.junit.Assert.assertTrue(e.isAuthError)
        }
    }

    private fun raw(code: Int): okhttp3.Response = okhttp3.Response.Builder()
        .request(Request.Builder().url("https://www.youtube.com/youtubei/v1/browse?key=secret").build())
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("")
        .build()

    @Suppress("UNCHECKED_CAST")
    private fun answeringCall(response: Response<String>): Call<String> = Proxy.newProxyInstance(Call::class.java.classLoader, arrayOf<Class<*>>(Call::class.java)) { _, method, _ ->
        if ("execute" == method.name) response else null
    } as Call<String>
}
