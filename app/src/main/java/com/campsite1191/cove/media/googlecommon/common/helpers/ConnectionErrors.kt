package com.campsite1191.cove.media.googlecommon.common.helpers

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.chromium.net.NetworkException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Whether a request failed on its connection: it didn't connect, its name didn't resolve, or its answer didn't come. Not an answer
 * of the server (a response code, a body that doesn't parse): one that failed so says nothing of the client or what was asked.
 * The app's fixes go by it (e.g. ErrorFixerController: the network, not the client), so it's told from the exception itself, through
 * its causes (each layer wraps it: OkHttpManager and RetrofitHelper in an IllegalStateException, the player in an
 * HttpDataSourceException). Cronet's are told by their error code (see NetworkException).
 */
object ConnectionErrors {
    const val TIMED_OUT = "timed out"
    const val NO_ADDRESS = "name not resolved"
    const val REFUSED = "refused"
    const val UNREACHABLE = "unreachable"

    /**
     * The device has no network: Cronet says so (ERR_INTERNET_DISCONNECTED), where another engine's request fails in its lookup
     */
    const val DISCONNECTED = "no network"

    /**
     * E.g. "Trust anchor for certification path not found": something else answered for the server (a captive portal, a filter)
     */
    const val TLS_FAILED = "TLS failed"

    /**
     * E.g. "Connection reset", "Broken pipe"
     */
    const val BROKEN = "connection broken"

    /**
     * Of OkHttpManager's exception for a request that got no answer, before its URL (see OkHttpManager#doRequest)
     */
    private const val REQUEST_TO = "request to "

    @JvmStatic
    fun isConnectionError(error: Throwable?): Boolean = describe(error) != null

    /**
     * Of the first connection failure among it and its causes, e.g. "timed out". Null for one that isn't a connection's, and for an
     * interrupted request that didn't time out: it was cancelled. One that failed at once (refused, unreachable) with another route's
     * that took its time suppressed in it, the latter's (see #describeSlowRoute).
     */
    @JvmStatic
    fun describe(error: Throwable?): String? {
        var cause = error

        while (cause != null) {
            val description = describeOne(cause)

            if (description != null) {
                val slowRoute = if (REFUSED == description || UNREACHABLE == description) describeSlowRoute(cause) else null
                return slowRoute ?: description
            }

            if (cause.cause === cause) {
                break
            }

            cause = cause.cause
        }

        return null
    }

    /**
     * Of the first connection failure among it and its causes (see #describe), with the host of the request that failed when its
     * exception names it, e.g. "TLS failed (www.google.com)": BotGuard's requests go to two hosts, www.youtube.com and the
     * interpreter's www.google.com, and a network may block one only (N888ND4C: www.google.com failed TLS for days while YouTube
     * played). Null as #describe is.
     */
    @JvmStatic
    fun describeWithHost(error: Throwable?): String? {
        val description = describe(error) ?: return null
        val host = hostOf(error)

        return if (host != null) "$description ($host)" else description
    }

    /**
     * Of the request that failed, its host, e.g. www.google.com: OkHttpManager names its URL in the exception it throws ("Interrupted
     * OkHttp request to https://…", see OkHttpManager#doRequest). Null for none named among it and its causes.
     */
    @JvmStatic
    fun hostOf(error: Throwable?): String? {
        var cause = error

        while (cause != null) {
            val message = cause.message
            val index = if (message != null) message.indexOf(REQUEST_TO) else -1

            if (index >= 0) {
                val url = message!!.substring(index + REQUEST_TO.length).trim()
                val space = url.indexOf(' ')
                val parsed = (if (space > 0) url.substring(0, space) else url).toHttpUrlOrNull()

                if (parsed != null) {
                    return parsed.host
                }
            }

            if (cause.cause === cause) {
                break
            }

            cause = cause.cause
        }

        return null
    }

    /**
     * Of the other routes' failures OkHttp's fast fallback suppressed in the one it throws (the first route's), one that took its time: a
     * timeout or a TLS failure. CXDK96NY, WJC1078J, KZT4NKF7, V621CS34: IPv6 refused in 5 ms, then IPv4's TLS handshake timed out after
     * 12 s, and every load error read "refused". Null for none.
     */
    private fun describeSlowRoute(error: Throwable): String? {
        for (suppressed in error.suppressed) {
            val description = describe(suppressed)

            if (TIMED_OUT == description || TLS_FAILED == description) {
                return description
            }
        }

        return null
    }

    private fun describeOne(error: Throwable): String? {
        // Cronet's (the player's engine, see CronetDataSource): its error code, the message being the net:: error's name. A Wi-Fi drop
        // read as Cronet's own failure switched the player's engine for good (3TKGJY3Z #3: ERR_INTERNET_DISCONNECTED).
        if (error is NetworkException) {
            return describeCronet(error.errorCode)
        }

        if (error is SocketTimeoutException) {
            return TIMED_OUT
        }

        // Interrupted: cancelled (e.g. the thread stopped), not the connection's
        if (error is InterruptedIOException) {
            return null
        }

        if (error is UnknownHostException) {
            return NO_ADDRESS
        }

        if (error is NoRouteToHostException) {
            return UNREACHABLE
        }

        if (error is ConnectException) {
            val message = error.message
            return if (message != null && message.contains("ENETUNREACH")) UNREACHABLE else REFUSED
        }

        if (error is SSLException) {
            return TLS_FAILED
        }

        if (error is SocketException) {
            val message = error.message
            // Closed by the app (a cancelled call), not by the network
            return if ("Socket closed" == message || "Socket is closed" == message) null else BROKEN
        }

        return null
    }

    /**
     * Of a Cronet request that failed (see NetworkException#getErrorCode). Null for QUIC's protocol failing and any other error: the
     * protocol's or the engine's, which another engine may not have (e.g. a network that blocks QUIC).
     */
    private fun describeCronet(errorCode: Int): String? {
        return when (errorCode) {
            NetworkException.ERROR_HOSTNAME_NOT_RESOLVED -> NO_ADDRESS
            NetworkException.ERROR_INTERNET_DISCONNECTED -> DISCONNECTED
            NetworkException.ERROR_TIMED_OUT,
            NetworkException.ERROR_CONNECTION_TIMED_OUT -> TIMED_OUT
            NetworkException.ERROR_CONNECTION_REFUSED -> REFUSED
            NetworkException.ERROR_ADDRESS_UNREACHABLE -> UNREACHABLE
            NetworkException.ERROR_NETWORK_CHANGED,
            NetworkException.ERROR_CONNECTION_CLOSED,
            NetworkException.ERROR_CONNECTION_RESET -> BROKEN
            else -> null
        }
    }
}
