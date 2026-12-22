package com.campsite1191.cove.media.googlecommon.common.helpers

import android.util.Log
import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.JsonPath
import com.jayway.jsonpath.ParseContext
import com.jayway.jsonpath.spi.json.JsonSmartJsonProvider
import com.jayway.jsonpath.spi.mapper.JsonSmartMappingProvider
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.converters.json.JsonConverterFactory
import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPathSkip
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.converter.JsonPathConverterFactory
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.converter.JsonPathSkipConverterFactory
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathSkipTypeAdapter
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter.JsonPathTypeAdapter
import com.campsite1191.cove.media.googlecommon.common.converters.querystring.WithQueryString
import com.campsite1191.cove.media.googlecommon.common.converters.querystring.converter.QueryStringConverterFactory
import com.campsite1191.cove.media.googlecommon.common.converters.regexp.WithRegExp
import com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter.RegExpConverterFactory
import com.campsite1191.cove.media.googlecommon.common.models.gen.AuthErrorResponse
import com.campsite1191.cove.media.googlecommon.common.models.gen.ErrorResponse
import java.io.IOException
import java.net.ConnectException
import java.util.ArrayList
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Request
import retrofit2.Call
import retrofit2.Converter
import retrofit2.Response
import retrofit2.Retrofit

object RetrofitHelper {
    /**
     * Of the last request on each thread that couldn't connect (see takeConnectException)
     */
    private val sConnectException = ThreadLocal<ConnectException?>()

    /**
     * Of the last request on each thread whose answer wasn't a success: its HTTP code (see takeNoAnswerReason)
     */
    private val sErrorCode = ThreadLocal<Int?>()

    /**
     * Of the last request on each thread: the host that answered it, or that it couldn't connect to (see takeNoAnswerReason)
     */
    private val sHost = ThreadLocal<String?>()

    /**
     * Why the last request on this thread gave nothing, as its caller told it (see #setFailureReason): null for none
     */
    private val sToldReason = ThreadLocal<String?>()

    private val TAG = RetrofitHelper::class.java.simpleName

    // Ignored when specified url is absolute
    private const val DEFAULT_BASE_URL = "https://www.youtube.com"

    init {
        // A source of these that gives nothing says why and from which host (see Coroutines#NULL_RESULT)
        Coroutines.setNoResultReason { takeFailureReason() }
    }

    private fun <T> withJson(clazz: Class<T>): T = buildRetrofit(JsonConverterFactory.create()).create(clazz)

    private fun <T> withJsonPath(clazz: Class<T>): T = buildRetrofit(JsonPathConverterFactory.create()).create(clazz)

    /**
     * Skips first line of the response
     */
    private fun <T> withJsonPathSkip(clazz: Class<T>): T = buildRetrofit(JsonPathSkipConverterFactory.create()).create(clazz)

    private fun <T> withQueryString(clazz: Class<T>): T = buildRetrofit(QueryStringConverterFactory.create()).create(clazz)

    private fun <T> withRegExp(clazz: Class<T>): T = buildRetrofit(RegExpConverterFactory.create()).create(clazz)

    //public static <T> T get(Call<T> wrapper) {
    //    Response<T> response = getResponse(wrapper);
    //
    //    //handleResponseErrors(response);
    //
    //    return response != null ? response.body() : null;
    //}

    @JvmStatic
    fun <T> get(wrapper: Call<T>?): T? = get(wrapper, true)

    @JvmStatic
    fun <T> get(wrapper: Call<T>?, auth: Boolean): T? = get(wrapper, auth, false)

    @JvmStatic
    fun <T> getWithErrors(wrapper: Call<T>?): T? = getWithErrors(wrapper, true)

    @JvmStatic
    fun <T> getWithErrors(wrapper: Call<T>?, auth: Boolean): T? = get(wrapper, auth, true)

    /**
     * For an edit whose answer isn't read: throws unless the server took it, so that a lost edit isn't taken for a saved one
     */
    @JvmStatic
    fun <T> getWithErrorsStrict(wrapper: Call<T>?): T? {
        val response = getResponse(wrapper)

        handleResponseErrors(response)

        // Why and from which host, e.g. "refused (www.youtube.com)", "HTTP 500 (www.youtube.com)": "Can't connect to the server" and
        // "Unknown 500 error" named neither
        if (response == null || !response.isSuccessful) {
            throw IllegalStateException(takeNoAnswerReason())
        }

        return response.body()
    }

    private fun <T> get(wrapper: Call<T>?, auth: Boolean, withErrors: Boolean): T? {
        val response = getAuthResponse(wrapper, auth)

        if (withErrors) {
            // NOTE: Be careful. Best suited for transaction like methods (e.g. authentication).
            // Don't use it with BrowseService (invalid response) and others.
            handleResponseErrors(response)
        }

        return response?.body()
    }

    /**
     * The response as [get] gets it, to read its code before the body. Null when the server is down.
     */
    @JvmStatic
    fun <T> getAuthResponse(wrapper: Call<T>?, auth: Boolean): Response<T>? {
        if (!auth) {
            RetrofitOkHttpHelper.addAuthSkip(wrapper!!.request())
        }

        return getResponse(wrapper)
    }

    @JvmStatic
    fun <T> getHeaders(wrapper: Call<T>?): Headers? {
        val response = getResponse(wrapper)

        return response?.headers()
    }

    @JvmStatic
    fun <T> getResponse(wrapper: Call<T>?): Response<T>? {
        sConnectException.remove()
        sErrorCode.remove()
        sHost.remove()
        sToldReason.remove()
        // A /next it makes is recorded (see NextExchanges): its response, or why none came
        val outerExchange = NextExchanges.begin()
        var answered: Response<T>? = null
        var failure: Throwable? = null

        try {
            val response = wrapper!!.execute()
            answered = response

            if (response != null) {
                // The one that answered, after any redirect
                sHost.set(response.raw().request.url.host)

                if (!response.isSuccessful) {
                    sErrorCode.set(response.code())
                }
            }

            return response
        } catch (e: ConnectException) {
            // ConnectException - server is down or address is banned (returnyoutubedislikeapi.com)
            e.printStackTrace()
            sConnectException.set(e)
            val url = urlOf(wrapper)
            sHost.set(url?.host)
            failure = if (url != null) IllegalStateException("$e, request to $url", e) else e
        } catch (e: IOException) {
            // SocketException - no internet
            // InterruptedIOException - Thread interrupted. Thread died!!
            // UnknownHostException: Unable to resolve host (DNS error) Thread died?
            e.printStackTrace()
            val url = urlOf(wrapper)

            // notify caller about network condition. With its URL, as OkHttpManager's: what the user is told names the host (see
            // ConnectionErrors#describeWithHost), e.g. "timed out (www.youtube.com)"
            val thrown = if (url != null) IllegalStateException("$e, request to $url", e) else IllegalStateException(e)
            failure = thrown
            throw thrown
        } catch (e: RuntimeException) {
            failure = e
            throw e
        } finally {
            NextExchanges.end(outerExchange, answered, failure)
        }

        return null
    }

    /**
     * Without its query (keys, ids), null when not known
     */
    private fun urlOf(wrapper: Call<*>?): HttpUrl? {
        return try {
            val request: Request = wrapper!!.request()

            request.url.newBuilder().query(null).fragment(null).build()
        } catch (e: RuntimeException) {
            null
        }
    }

    /**
     * Why the last request on this thread got no response (see getResponse): it couldn't connect. Null when it got one, or failed
     * otherwise (that one is thrown). Without it, a refused connection looked like a server that answered with nothing (a client's
     * null_response, see VideoInfoService#toAttempt). Taken once.
     */
    @JvmStatic
    fun takeConnectException(): ConnectException? {
        val result = sConnectException.get()
        sConnectException.remove()

        return result
    }

    /**
     * Why the last request on this thread gave [get] nothing to read, and from where: it couldn't connect (as
     * ConnectionErrors says it, e.g. "refused (www.youtube.com)"), the server answered with an HTTP error ("HTTP 429
     * (www.youtube.com)"), or its answer was empty or not understood ("empty answer (www.youtube.com)"). The host lets the user
     * see which server failed, and a report say it (N888ND4C: www.google.com failed TLS for days while YouTube played). A failure
     * thrown (e.g. a timeout) isn't one of these. Taken once, with takeConnectException's. A proxy refusing YouTube's /next read
     * "fromNullable result is null", which no one was told of, and the end of the video waited for it for good (electriceel#157).
     */
    @JvmStatic
    fun takeNoAnswerReason(): String {
        val reason = takeFailureReason()

        return reason ?: withHost("empty answer", takeHost())
    }

    /**
     * As takeNoAnswerReason, of a request that failed only: an HTTP error ("HTTP 429 (www.youtube.com)") or a connection that didn't
     * connect ("refused (www.youtube.com)"). Null for one that answered (a body empty or not understood may be a page with nothing in
     * it), or none made. Taken once. A source of these that gives nothing says it (see Coroutines#NULL_RESULT).
     */
    @JvmStatic
    fun takeFailureReason(): String? {
        val connectException = takeConnectException()
        val code = sErrorCode.get()
        sErrorCode.remove()
        val toldReason = sToldReason.get()
        sToldReason.remove()

        if (toldReason != null) {
            takeHost()
            return toldReason
        }

        if (connectException != null) {
            val description = ConnectionErrors.describe(connectException)
            return withHost(description ?: ConnectionErrors.REFUSED, takeHost())
        }

        if (code != null) {
            return withHost("HTTP $code", takeHost())
        }

        return null
    }

    /**
     * Why the last request on this thread gave nothing, said by its caller in place of the reason its answer makes (see
     * takeFailureReason), with the host: e.g. "HTTP 403 automated queries (www.youtube.com)", Google's refusal page rather than YouTube's
     * own error. Kept till taken, or till the next request on the thread.
     */
    @JvmStatic
    fun setFailureReason(reason: String?) {
        sToldReason.set(reason)
    }

    /**
     * Of the last request on this thread, taken once (see takeNoAnswerReason)
     */
    private fun takeHost(): String? {
        val host = sHost.get()
        sHost.remove()

        return host
    }

    /**
     * E.g. "HTTP 429 (www.youtube.com)": a reason shown to the user, with the host of the server it came from when it's known
     */
    @JvmStatic
    fun withHost(reason: String, host: String?): String = if (host != null) "$reason ($host)" else reason

    @JvmStatic
    fun <T> adaptJsonPathSkip(clazz: Class<*>): JsonPathTypeAdapter<T> {
        val conf = Configuration
            .builder()
            .mappingProvider(JsonSmartMappingProvider())
            .jsonProvider(JsonSmartJsonProvider())
            .build()

        val parser: ParseContext = JsonPath.using(conf)

        return JsonPathSkipTypeAdapter(parser, clazz)
    }

    @JvmStatic
    fun buildRetrofit(factory: Converter.Factory): Retrofit = createBuilder()
        .addConverterFactory(factory)
        .build()

    private fun createBuilder(): Retrofit.Builder {
        val retrofitBuilder = Retrofit.Builder().baseUrl(DEFAULT_BASE_URL)

        retrofitBuilder.client(RetrofitOkHttpHelper.client)

        return retrofitBuilder
    }

    /**
     * Get cookie pair as a string: cookieName=cookieValue
     */
    @JvmStatic
    fun <T> getCookie(response: Response<T>?, cookieName: String): String? {
        if (response == null) {
            return null
        }

        val cookies = response.headers().values("Set-Cookie")

        for (cookie in cookies) {
            if (cookie.startsWith(cookieName)) {
                return cookie.split(";")[0]
            }
        }

        return null
    }

    /**
     * Get cookie pairs as a colon delimited string: cookieName=cookieValue; cookieName=cookieValue
     */
    @JvmStatic
    fun <T> getCookies(response: Response<T>?): String? {
        if (response == null) {
            return null
        }

        val result = ArrayList<String>()

        val cookies = response.headers().values("Set-Cookie")

        for (cookie in cookies) {
            result.add(cookie.split(";")[0])
        }

        return if (result.isEmpty()) null else Helpers.join("; ", *result.toTypedArray())
    }

    @JvmStatic
    fun <T> create(clazz: Class<T>): T {
        val annotations = clazz.annotations

        for (annotation in annotations) {
            if (annotation is WithRegExp) {
                return withRegExp(clazz)
            } else if (annotation is WithJsonPath) {
                return withJsonPath(clazz)
            } else if (annotation is WithJsonPathSkip) {
                return withJsonPathSkip(clazz)
            } else if (annotation is WithQueryString) {
                return withQueryString(clazz)
            } else if (annotation is WithJson) {
                return withJson(clazz)
            }
        }

        throw IllegalStateException("RetrofitHelper: unknown class: " + clazz.name)
    }

    private fun <T> handleResponseErrors(response: Response<T>?) {
        if (response == null || response.body() != null) {
            return
        }

        // 428 - sign in error. The normal behavior when the app constantly pulling for the user code.
        // 401 - Unauthorized
        if (response.code() == 400 || response.code() == 401 || response.code() == 403 || response.code() == 428) {
            try {
                response.errorBody().use { body ->
                    var errorMsg: String? = null
                    var errorDescription: String? = null
                    val errorData = body?.string()

                    try {
                        val error = if (errorData.isNullOrBlank()) null else APP_JSON.decodeFromString<ErrorResponse?>(errorData)
                        errorMsg = error?.error?.let { ErrorResponse::class.java.simpleName + ": " + it.message }
                    } catch (e: SerializationException) {
                        val authError = if (errorData.isNullOrBlank()) null else APP_JSON.decodeFromString<AuthErrorResponse?>(errorData)
                        errorMsg = "AuthError: " + authError?.error
                        // Why, e.g. invalid_grant: "Token has been expired or revoked." or "Bad Request"
                        errorDescription = authError?.error_description
                    }

                    errorMsg = withHost(errorMsg ?: "HTTP " + response.code(), response.raw().request.url.host)

                    Log.e(TAG, if (errorDescription != null) String.format("%s (%s)", errorMsg, errorDescription) else errorMsg)
                    throw IllegalStateException(errorMsg)
                }
            } catch (e: IOException) {
                // handle failure to read error
            }
        }
    }
}
