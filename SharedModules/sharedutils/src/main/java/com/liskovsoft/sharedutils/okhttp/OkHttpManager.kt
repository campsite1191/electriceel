package com.liskovsoft.sharedutils.okhttp

import android.util.Log
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.HashMap

open class OkHttpManager private constructor(enableProfiler: Boolean) {
    private val mEnableProfiler: Boolean = enableProfiler
    private var mClient: OkHttpClient? = null

    open fun doRequest(url: String): Response {
        return doRequest(url, client)
    }

    open fun doRequest(url: String, headers: Map<String, String>?, postBody: String?, contentType: String?): Response {
        return if (postBody == null) doGetRequest(url, headers) else doPostRequest(url, headers, postBody, contentType)
    }

    open fun doGetRequest(url: String): Response {
        return doGetRequest(url, client)
    }

    open fun doGetRequest(url: String, headers: Map<String, String>?): Response {
        if (headers == null) {
            Log.d(TAG, "Headers are null... doing regular request...")
            return doGetRequest(url, client)
        }

        return doGetRequest(url, client, headers)
    }

    open fun doPostRequest(url: String, headers: Map<String, String>?, postBody: String?, contentType: String?): Response {
        return doPostRequest(url, client, headers, postBody, contentType)
    }

    open fun doHeadRequest(url: String): Response {
        return doHeadRequest(url, client)
    }

    /**
     * NOTE: default method is GET
     */
    open fun doRequest(url: String, client: OkHttpClient): Response {
        val okHttpRequest = Request.Builder()
            .url(url)
            .build()

        return doRequest(client, okHttpRequest)
    }

    /**
     * NOTE: default method is GET
     */
    open fun doRequest(url: String, client: OkHttpClient, headers: Map<String, String>?): Response {
        val safeHeaders: Map<String, String> = headers ?: HashMap()

        val okHttpRequest = Request.Builder()
            .url(url)
            .headers(safeHeaders.toHeaders())
            .build()

        return doRequest(client, okHttpRequest)
    }

    private fun doPostRequest(url: String, client: OkHttpClient, headers: Map<String, String>?, body: String?, contentType: String?): Response {
        val safeHeaders: Map<String, String> = headers ?: HashMap()

        val okHttpRequest = Request.Builder()
            .url(url)
            .headers(safeHeaders.toHeaders())
            .post((body ?: throw NullPointerException("body == null")).toRequestBody(contentType?.toMediaTypeOrNull()))
            .build()

        return doRequest(client, okHttpRequest)
    }

    private fun doGetRequest(url: String, client: OkHttpClient, headers: Map<String, String>): Response {
        val okHttpRequest = Request.Builder()
            .url(url)
            .headers(headers.toHeaders())
            .get()
            .build()

        return doRequest(client, okHttpRequest)
    }

    private fun doGetRequest(url: String, client: OkHttpClient): Response {
        val okHttpRequest = Request.Builder()
            .url(url)
            .get()
            .build()

        return doRequest(client, okHttpRequest)
    }

    private fun doHeadRequest(url: String, client: OkHttpClient): Response {
        val okHttpRequest = Request.Builder()
            .url(url)
            .head()
            .build()

        return doRequest(client, okHttpRequest)
    }

    private fun doRequest(client: OkHttpClient, okHttpRequest: Request): Response {
        return try {
            client.newCall(okHttpRequest).execute()
        } catch (ex: IOException) {
            Log.e(TAG, ex.message ?: "null") // network error
            // Its URL names the host what the user is told names (see ConnectionErrors#describeWithHost), not its query (keys, ids)
            throw IllegalStateException("Interrupted OkHttp request to "
                    + okHttpRequest.url.newBuilder().query(null).fragment(null).build(), ex)
        }
    }

    open val client: OkHttpClient
        get() {
            val current = mClient
            if (current != null) {
                return current
            }

            OkHttpCommons.enableProfiler = mEnableProfiler
            val created = OkHttpCommons.setupBuilder(OkHttpClient.Builder()).build()
            mClient = created
            return created
        }

    companion object {
        private const val TAG = "OkHttpManager"
        private var sInstance: OkHttpManager? = null

        @JvmStatic
        fun instance(): OkHttpManager {
            return instance(true) // profiler is enabled by default
        }

        @JvmStatic
        fun instance(enableProfiler: Boolean): OkHttpManager {
            var result = sInstance
            if (result == null) {
                result = OkHttpManager(enableProfiler)
                sInstance = result
            }

            return result
        }

        @JvmStatic
        fun unhold() {
            sInstance = null
        }

        /**
         * IPv6 doesn't connect this app run, and the test is on (see GlobalPreferences.isIpv6TestEnabled): only IPv4 is to be used.
         * The client's lookups leave IPv6 out. The network engines that can't, have to be replaced with this client.
         */
        @JvmStatic
        fun isIpv6Disabled(): Boolean {
            return Ipv6CheckDns.isIpv6Disabled()
        }

        @JvmStatic
        fun getConnectTimeoutMs(): Long {
            return OkHttpCommons.CONNECT_TIMEOUT_MS
        }

        @JvmStatic
        fun getReadTimeoutMs(): Long {
            return OkHttpCommons.READ_TIMEOUT_MS
        }

        @JvmStatic
        fun getWriteTimeoutMs(): Long {
            return OkHttpCommons.WRITE_TIMEOUT_MS
        }
    }
}
