package com.campsite1191.cove.media.youtubeapi.search.v2

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Regression test for the anonymous fallback in [SearchService2.getSearch].
 *
 * The service first tries the authenticated request and, when that yields no body (bot check,
 * expired token), retries anonymously. A retrofit [Call] is single-shot: `OkHttpCall.execute()`
 * raises `executed` before dispatching and throws on any later attempt. Reusing the same instance
 * for the retry therefore never falls back - it always throws instead.
 *
 * The contract is pinned with a fake Call rather than a live server, so these tests need no network
 * and no extra test dependency.
 */
class SearchCallRetryTest {
    /** Mirrors retrofit2.OkHttpCall's single-shot semantics. */
    private class SingleShotCall<T>(private val pendingResponses: MutableList<Response<T>>) : Call<T> {
        private val httpRequest: Request = Request.Builder().url("https://www.youtube.com/youtubei/v1/search").build()
        private var executed = false

        var executeCount = 0
            private set

        override fun execute(): Response<T> {
            // Matches OkHttpCall: the flag is raised before dispatch, so even a failed call is spent.
            if (executed) {
                throw IllegalStateException("Already executed.")
            }
            executed = true
            executeCount++
            return pendingResponses.removeAt(0)
        }

        override fun clone(): Call<T> = SingleShotCall(pendingResponses)

        override fun isExecuted(): Boolean = executed

        override fun request(): Request = httpRequest

        override fun cancel() {
            // no-op
        }

        override fun isCanceled(): Boolean = false

        override fun enqueue(callback: Callback<T>) {
            throw UnsupportedOperationException()
        }

        override fun timeout(): Timeout = Timeout.NONE
    }

    private fun errorResponse(): Response<String> =
        Response.error(403, "{}".toResponseBody("application/json".toMediaType()))

    @SafeVarargs
    private fun responses(vararg items: Response<String>): MutableList<Response<String>> = items.toMutableList()

    /**
     * NOTE: these exercise the retry through the single-argument RetrofitHelper.get(), not the
     * two-argument auth=false overload the production code uses for the second attempt. The
     * auth=false path calls RetrofitOkHttpHelper.addAuthSkip(), whose class initialiser reaches
     * DeviceHelpers -> android.os.Build.MANUFACTURER and NPEs on a plain JVM. The auth flag is
     * orthogonal to the defect: what breaks the fallback is reusing a spent Call.
     */
    @Test
    fun retryOnAClonedCallReachesTheSecondRequest() {
        val call = SingleShotCall(responses(errorResponse(), Response.success("results")))

        // The shape used by SearchService2.getSearch after the fix.
        val first = RetrofitHelper.get(call)
        val result = first ?: RetrofitHelper.get(call.clone())

        assertEquals("results", result)
    }

    @Test(expected = IllegalStateException::class)
    fun retryOnTheSameCallThrowsInsteadOfFallingBack() {
        val call = SingleShotCall(responses(errorResponse(), Response.success("results")))

        // The pre-fix shape. Documents why the fallback could never run.
        val first = RetrofitHelper.get(call)
        assertNull(first)
        RetrofitHelper.get(call)
    }

    @Test
    fun nonSuccessResponseYieldsNullBodySoTheFallbackIsTriggered() {
        val call = SingleShotCall(responses(errorResponse()))

        // RetrofitHelper.get returns response.body(), which retrofit leaves null for an error
        // response - that is what makes the fallback fire in the first place.
        assertNull(RetrofitHelper.get(call))
        assertEquals(1, call.executeCount)
    }

    @Test
    fun aSpentCallIsMarkedExecutedEvenAfterAFailedResponse() {
        val call = SingleShotCall(responses(errorResponse()))

        RetrofitHelper.get(call)

        // retrofit raises the flag before dispatching, so a 403 still spends the Call - which is
        // why the pre-fix code could never retry, not even on the error path it was written for.
        assertTrue(call.isExecuted())
    }
}
