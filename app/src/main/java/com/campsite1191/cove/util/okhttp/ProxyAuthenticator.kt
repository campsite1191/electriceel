package com.campsite1191.cove.util.okhttp

import com.campsite1191.cove.config.prefs.ProxyConfig
import com.campsite1191.cove.config.prefs.ProxyType
import com.campsite1191.cove.util.proxy.ProxySettings
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.net.Authenticator as JavaAuthenticator
import java.net.PasswordAuthentication

/**
 * The login of the app's HTTP proxy (see [ProxyConfig]). OkHttp doesn't ask java.net.Authenticator for an HTTP proxy's login, so a
 * proxy that asked for one (HTTP 407) got none, and nothing loaded through it. SOCKS5 logs in through the JDK's socket, which does
 * ask: [Socks5Authenticator] answers that (installed with [installSocks5Authenticator]).<br></br>
 * The settings are read at each challenge, so a login changed in them applies at once, and one removed isn't sent.
 */
class ProxyAuthenticator(
    private val configProvider: () -> ProxyConfig = { ProxySettings.config }
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        // Only the proxy's challenge: 401 is the server's
        if (response.code != HTTP_PROXY_AUTH_REQUIRED) {
            return null
        }

        val request = response.request

        // Sent a login already, and refused: another try would be refused the same way
        if (request.header(PROXY_AUTHORIZATION) != null) {
            return null
        }

        val config = configProvider()

        if (!config.isUsable || config.type != ProxyType.HTTP || !config.hasCredentials) {
            return null
        }

        return request.newBuilder()
            .header(PROXY_AUTHORIZATION, Credentials.basic(config.username, config.password))
            .build()
    }

    companion object {
        private const val HTTP_PROXY_AUTH_REQUIRED = 407
        private const val PROXY_AUTHORIZATION = "Proxy-Authorization"

        /**
         * Makes the SOCKS5 proxy's login answerable: the JDK's socket asks the default java.net.Authenticator (see
         * [Socks5Authenticator]).
         */
        @JvmStatic
        fun installSocks5Authenticator() {
            JavaAuthenticator.setDefault(Socks5Authenticator())
        }
    }
}

/**
 * The login of a SOCKS5 proxy, which OkHttp's Authenticator never sees: the JDK's SOCKS socket asks java.net.Authenticator for it.
 * Answers only for the proxy in the settings, and only when it's a SOCKS5 one with a login.
 */
private class Socks5Authenticator : JavaAuthenticator() {
    override fun getPasswordAuthentication(): PasswordAuthentication? {
        val config = ProxySettings.config

        if (!config.isUsable || config.type != ProxyType.SOCKS5 || !config.hasCredentials) {
            return null
        }

        // Asked for another server: not ours
        val host = requestingHost
        if (host != null && !host.equals(config.host, ignoreCase = true)) {
            return null
        }

        if (requestingPort != config.port) {
            return null
        }

        return PasswordAuthentication(config.username, config.password.toCharArray())
    }
}
