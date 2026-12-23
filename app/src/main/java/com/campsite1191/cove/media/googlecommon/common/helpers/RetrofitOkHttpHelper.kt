package com.campsite1191.cove.media.googlecommon.common.helpers

import android.os.SystemClock
import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import com.campsite1191.cove.util.cronet.CronetManager
import com.campsite1191.cove.util.okhttp.OkHttpManager
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.util.proxy.ProxySettings
import com.google.net.cronet.okhttptransport.CronetInterceptor
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request

internal object RetrofitOkHttpHelper {
    private val TAG = RetrofitOkHttpHelper::class.java.simpleName

    // Added and removed from many threads at once (e.g. the parallel category lookups). A plain list got corrupted,
    // and every request after that failed in the interceptor (ArrayIndexOutOfBoundsException in ArrayList.remove).
    private val authSkipList: MutableSet<Request> = Collections.newSetFromMap(ConcurrentHashMap<Request, Boolean>())

    @JvmStatic
    val authHeaders = mutableMapOf<String, String>()

    /**
     * The auth headers of the requests made on this thread, when it has its own: another account's than the selected one
     * (see callWithAuthHeaders)
     */
    private val threadAuthHeaders = ThreadLocal<Map<String, String>>()

    @JvmStatic
    val client: OkHttpClient by lazy { createClient() }

    @Volatile
    private var cronet: Interceptor? = null
    private val cronetLock = Any()

    @JvmStatic
    var disableCompression: Boolean = false

    /**
     * Makes the authorization header again when a request with it got 401: the token was revoked or expired early (e.g. the password
     * was changed). Only the one that made the header does it.
     */
    fun interface UnauthorizedHandler {
        /**
         * @return the header to retry the request with, null when the header isn't its own or none can be made
         */
        fun onUnauthorized(header: String): String?
    }

    private val unauthorizedHandlers = CopyOnWriteArrayList<UnauthorizedHandler>()

    @JvmStatic
    fun addUnauthorizedHandler(handler: UnauthorizedHandler) {
        unauthorizedHandlers.addIfAbsent(handler)
    }

    @JvmStatic
    fun removeUnauthorizedHandler(handler: UnauthorizedHandler) {
        unauthorizedHandlers.remove(handler)
    }

    @JvmStatic
    fun addAuthSkip(request: Request) {
        authSkipList.add(request)
    }

    /**
     * The requests the callable makes on this thread have these auth headers, whatever the selected account's are.
     * Empty: none, signed out.
     */
    @JvmStatic
    @Throws(Exception::class)
    fun <T> callWithAuthHeaders(headers: Map<String, String>, callable: Callable<T>): T {
        val previous = threadAuthHeaders.get()
        threadAuthHeaders.set(headers)

        try {
            return callable.call()
        } finally {
            if (previous != null) threadAuthHeaders.set(previous) else threadAuthHeaders.remove()
        }
    }

    /**
     * The ones of the requests made on this thread: its own (see callWithAuthHeaders), else the selected account's
     */
    @JvmStatic
    fun getRequestAuthHeaders(): Map<String, String> = threadAuthHeaders.get() ?: authHeaders

    private val commonHeaders = mapOf(
        // Enable compression in production
        "Accept-Encoding" to DefaultHeaders.ACCEPT_ENCODING,
    )

    private val apiHeaders = mapOf(
        "User-Agent" to DefaultHeaders.APP_USER_AGENT,
        "Referer" to DefaultHeaders.REFERER
    )

    private val apiPrefixes = arrayOf(
        "https://www.googleapis.com/upload/drive/v3",
        "https://www.googleapis.com/drive/v3",
        "https://m.youtube.com/youtubei/v1/",
        "https://www.youtube.com/youtubei/v1/",
        "https://youtubei.googleapis.com/youtubei/v1",
        "https://www.youtube.com/api/stats/",
        "https://clients1.google.com/complete/"
    )

    /**
     * NOTE: visitor header could broke many apis. E.g. VisitorService
     */
    private val visitorApiSuffixes = arrayOf(
        "/youtubei/v1/browse",
        "/youtubei/v1/search",
        "/youtubei/v1/player",
        "/youtubei/v1/reel/",
        "/youtubei/v1/next",
        "/api/stats/",
    )

    private val tParamSuffixes = listOf("/browse", "/next", "/reel", "/playlist")

    private fun createClient(): OkHttpClient {
        val base = OkHttpManager.instance().client
        val builder = base.newBuilder()
        // Each /next as it went (see NextExchanges)
        builder.eventListenerFactory(NextExchanges.eventListenerFactory(base.eventListenerFactory))
        addCommonHeaders(builder)
        addCronetInterceptor(builder)
        return builder.build()
    }

    private fun addCommonHeaders(builder: OkHttpClient.Builder) {
        builder.addInterceptor { chain ->
            val request = chain.request()
            val headers = request.headers
            val requestBuilder = request.newBuilder()

            applyHeaders(this.commonHeaders, headers, requestBuilder)

            val url = request.url.toString()

            if (apiPrefixes.any { url.startsWith(it) }) {
                val doSkipAuth = authSkipList.remove(request)

                // Empty Home fix (anonymous user) and improve Recommendations for everyone
                if (visitorApiSuffixes.any { url.contains(it) })
                    headers["X-Goog-Visitor-Id"] ?: AppService.instance().getVisitorData()?.let { requestBuilder.header("X-Goog-Visitor-Id", it) }

                applyHeaders(this.apiHeaders, headers, requestBuilder)

                val tParam = if (tParamSuffixes.any { url.contains(it) }) YouTubeHelper.generateTParameter() else null
                val requestAuthHeaders = getRequestAuthHeaders()

                if (requestAuthHeaders.isEmpty() || doSkipAuth) {
                    applyQueryKeys(mapOf("key" to AppConstants.API_KEY, "prettyPrint" to "false", "t" to tParam),
                        request, requestBuilder)
                } else {
                    applyQueryKeys(mapOf("prettyPrint" to "false", "t" to tParam), request, requestBuilder)
                    applyHeaders(requestAuthHeaders, headers, requestBuilder)
                }
            }

            val authRequest = requestBuilder.build()
            val response = chain.proceed(authRequest)
            val header = authRequest.header("Authorization")

            if (response.code != 401 || header == null || authRequest.body?.isOneShot() == true) {
                return@addInterceptor response
            }

            // Retried once, with the header made again
            NextExchanges.onUnauthorized()
            val tokenStartMs = SystemClock.elapsedRealtime()
            val newHeader = getNewHeader(header)
            NextExchanges.onToken(newHeader != null, SystemClock.elapsedRealtime() - tokenStartMs)

            if (newHeader == null) {
                return@addInterceptor response
            }

            response.close()
            chain.proceed(authRequest.newBuilder().header("Authorization", newHeader).build())
        }
    }

    private fun getNewHeader(header: String): String? {
        for (handler in unauthorizedHandlers) {
            try {
                handler.onUnauthorized(header)?.takeIf { it != header }?.let { return it }
            } catch (e: Exception) {
                Log.e(TAG, String.format("Can't make the authorization header again: %s", e.message))
            }
        }

        return null
    }

    private fun applyHeaders(newHeaders: Map<String, String?>, oldHeaders: Headers, builder: Request.Builder) {
        for (header in newHeaders) {
            if (disableCompression && header.key == "Accept-Encoding") {
                continue
            }

            // Don't override existing headers
            oldHeaders[header.key] ?: header.value?.let { builder.header(header.key, it) } // NOTE: don't remove null check
        }
    }

    private fun applyQueryKeys(keys: Map<String, String?>, request: Request, builder: Request.Builder) {
        val originUrl = request.url

        var newUrlBuilder: HttpUrl.Builder? = null

        for (entry in keys) {
            // Don't override existing keys
            originUrl.queryParameter(entry.key) ?: run {
                if (entry.value == null)
                    return@run

                if (newUrlBuilder == null) {
                    newUrlBuilder = originUrl.newBuilder()
                }

                newUrlBuilder?.addQueryParameter(entry.key, entry.value)
            }
        }

        newUrlBuilder?.run {
            builder.url(build())
        }
    }

    /**
     * The engine is made on the first request's thread: the app's first prefs make this client on the main thread, and making the
     * engine loads its native library (see CronetManager#warmUp).
     */
    private fun addCronetInterceptor(builder: OkHttpClient.Builder) {
        // Cronet has no in-app proxy support, it only follows the Android system proxy: with the app's proxy on, the requests stay
        // OkHttp's, which uses it (see ProxySettings)
        if (ProxySettings.config.isUsable) {
            return
        }

        builder.addInterceptor { chain ->
            val interceptor = cronetInterceptor()
            interceptor?.intercept(chain) ?: chain.proceed(chain.request())
        }
    }

    private fun cronetInterceptor(): Interceptor? {
        cronet?.let { return it }

        synchronized(cronetLock) {
            cronet?.let { return it }

            // Not AppService's context: the service builds this client while it's being made, so asking for it here makes it again
            val context = GlobalPreferencesEntryPoint.context() ?: return null
            val engine = CronetManager.getEngine(context) ?: return null

            return CronetInterceptor.newBuilder(engine).build().also { cronet = it }
        }
    }
}
