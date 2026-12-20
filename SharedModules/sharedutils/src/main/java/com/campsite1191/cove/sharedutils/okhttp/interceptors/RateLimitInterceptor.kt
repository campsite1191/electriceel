package com.campsite1191.cove.sharedutils.okhttp.interceptors

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

open class RateLimitInterceptor : Interceptor {
    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        Log.d(TAG, "Intercepting....")

        val response = chain.proceed(chain.request())

        // 429 is how the api indicates a rate limit error
        if (!response.isSuccessful && response.code == 429) {
            Log.e(TAG, "To much requests. Waiting..." + response.message)

            try {
                Thread.sleep(1_000L)
            } catch (ignored: InterruptedException) {
                // NOP
            }
        }

        return response
    }

    companion object {
        private const val TAG = "RateLimitInterceptor"
    }
}
