package com.campsite1191.cove.sharedutils.okhttp.interceptors

import com.campsite1191.cove.sharedutils.okhttp.RequestScope
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Adds each call to the scope of the task that makes it (see RequestScope)
 */
open class RequestScopeInterceptor : Interceptor {
    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val scope: RequestScope? = RequestScope.current()

        if (scope != null) {
            scope.add(chain.call())
        }

        return chain.proceed(chain.request())
    }
}
