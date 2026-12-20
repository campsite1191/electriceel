package com.campsite1191.cove.sharedutils.okhttp

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestScopeTest {
    private val mClient = OkHttpClient()

    private fun newCall(): Call {
        return mClient.newCall(Request.Builder().url("http://127.0.0.1/").build())
    }

    @Test
    fun cancelCancelsTheCallsAdded() {
        val scope = RequestScope()
        val call = newCall()
        scope.add(call)

        scope.cancel()

        assertTrue(call.isCanceled())
    }

    @Test
    fun callAddedAfterCancelIsCancelledAtOnce() {
        val scope = RequestScope()
        scope.cancel()
        val call = newCall()

        scope.add(call)

        assertTrue(call.isCanceled())
    }

    @Test
    fun callsOfAnExitedScopeAreLeftAlone() {
        val scope = RequestScope()
        val previous = scope.enter()
        val call = newCall()
        scope.add(call)
        scope.exit(previous)

        scope.cancel()

        assertFalse(call.isCanceled())
    }

    @Test
    fun exitGivesBackTheScopeItReplaced() {
        val outer = RequestScope()
        val inner = RequestScope()

        val none = outer.enter()
        val previous = inner.enter()
        assertSame(inner, RequestScope.current())

        inner.exit(previous)
        assertSame(outer, RequestScope.current())

        outer.exit(none)
        assertNull(RequestScope.current())
    }
}
