package com.campsite1191.cove.model.errors

import java.io.IOException
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorMapperTest {
    @Test
    fun mapsHttpAndAuthErrorsWithRetryability() {
        val http503 = AppErrorMapper.from(
            ApiHttpException(503, "www.youtube.com", "Unavailable", false, "HTTP 503 (www.youtube.com)")
        )
        assertTrue(http503 is AppError.Http)
        assertTrue(http503.isRetryable)
        assertEquals(503, (http503 as AppError.Http).statusCode)

        val auth401 = AppErrorMapper.from(
            ApiHttpException(401, "www.youtube.com", "AuthError", true, "AuthError: invalid (www.youtube.com)")
        )
        assertTrue(auth401 is AppError.Auth)
        assertFalse(auth401.isRetryable)
    }

    @Test
    fun mapsOkHttpAndParseErrors() {
        val net = AppErrorMapper.from(
            OkHttpRequestException("https://www.youtube.com/watch?v=123".toHttpUrl(), IOException("timeout"))
        )
        assertTrue(net is AppError.Network)
        assertEquals("www.youtube.com", net.host)

        val parse = AppErrorMapper.from(SerializationException("bad json"))
        assertTrue(parse is AppError.Parse)
        assertFalse(parse.isRetryable)
    }

    @Test
    fun categoryEmptyErrorMapsAuthExceptionAndExposesSignInAction() {
        val context = org.mockito.Mockito.mock(android.content.Context::class.java)
        org.mockito.Mockito.`when`(context.getString(com.campsite1191.cove.R.string.action_signin)).thenReturn("Sign in")
        val authEx = ApiHttpException(401, "www.youtube.com", "AuthError", true, "AuthError: invalid (www.youtube.com)")
        val err = CategoryEmptyError(context, authEx)
        assertTrue(err.appError is AppError.Auth)
        assertEquals("Sign in", err.actionText)
    }
}
