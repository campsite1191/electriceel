package com.campsite1191.cove.util.okhttp

import com.campsite1191.cove.config.prefs.ProxyConfig
import com.campsite1191.cove.config.prefs.ProxyType
import okhttp3.Credentials
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The login the HTTP proxy is sent, and when it isn't
 */
class ProxyAuthenticatorTest {
    private val httpProxy = ProxyConfig(
        isEnabled = true,
        type = ProxyType.HTTP,
        host = "proxy",
        port = 8080,
        username = "user",
        password = "pass"
    )

    private fun response(code: Int, proxyAuthorization: String? = null): Response {
        val request = Request.Builder()
            .url("https://www.youtube.com/")
            .apply { if (proxyAuthorization != null) header("Proxy-Authorization", proxyAuthorization) }
            .build()

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("challenge")
            .build()
    }

    @Test
    fun loginIsSentOnAProxyChallenge() {
        val request = ProxyAuthenticator { httpProxy }.authenticate(null, response(407))

        assertEquals(Credentials.basic("user", "pass"), request!!.header("Proxy-Authorization"))
    }

    @Test
    fun serverChallengeIsNotAnswered() {
        assertNull(ProxyAuthenticator { httpProxy }.authenticate(null, response(401)))
    }

    @Test
    fun loginSentOnce() {
        assertNull(ProxyAuthenticator { httpProxy }.authenticate(null, response(407, Credentials.basic("user", "pass"))))
    }

    @Test
    fun noLoginIsSentWithoutCredentials() {
        assertNull(ProxyAuthenticator { httpProxy.copy(username = "") }.authenticate(null, response(407)))
    }

    @Test
    fun noLoginIsSentForSocks() {
        assertNull(ProxyAuthenticator { httpProxy.copy(type = ProxyType.SOCKS5) }.authenticate(null, response(407)))
    }

    @Test
    fun noLoginIsSentWhenOff() {
        assertNull(ProxyAuthenticator { httpProxy.copy(isEnabled = false) }.authenticate(null, response(407)))
    }
}
