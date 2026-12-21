package com.campsite1191.cove.util.okhttp

import com.campsite1191.cove.util.okhttp.interceptors.RequestScopeInterceptor
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OkHttpCommonsTest {
    @Test
    fun setupBuilderAddsRequestScopeInterceptor() {
        val client = OkHttpCommons.setupBuilder(OkHttpClient.Builder()).build()

        var found = false

        for (interceptor in client.interceptors) {
            found = found || interceptor is RequestScopeInterceptor
        }

        assertTrue("Disposing an Coroutines task wouldn't cancel the calls of the app's client", found)
    }
}
