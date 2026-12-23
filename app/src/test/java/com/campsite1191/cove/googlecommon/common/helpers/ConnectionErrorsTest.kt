package com.campsite1191.cove.media.googlecommon.common.helpers

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import org.chromium.net.NetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionErrorsTest {
    @Test
    fun eachConnectionFailureIsToldShort() {
        assertEquals(ConnectionErrors.TIMED_OUT, ConnectionErrors.describe(SocketTimeoutException("timeout")))
        assertEquals(ConnectionErrors.NO_ADDRESS, ConnectionErrors.describe(UnknownHostException("www.youtube.com")))
        assertEquals(ConnectionErrors.REFUSED, ConnectionErrors.describe(ConnectException("ECONNREFUSED")))
        assertEquals(ConnectionErrors.UNREACHABLE, ConnectionErrors.describe(ConnectException("ENETUNREACH (Network is unreachable)")))
        assertEquals(ConnectionErrors.UNREACHABLE, ConnectionErrors.describe(NoRouteToHostException()))
        assertEquals(
            ConnectionErrors.TLS_FAILED,
            ConnectionErrors.describe(SSLHandshakeException("Trust anchor for certification path not found."))
        )
        assertEquals(ConnectionErrors.BROKEN, ConnectionErrors.describe(SocketException("Connection reset")))
    }

    /**
     * CXDK96NY: OkHttp's fast fallback threw IPv6's refusal (5 ms) with IPv4's TLS timeout (12 s) suppressed in it, and every load error
     * read "refused". The route that took the time is told; a refusal alone stays one.
     */
    @Test
    fun aFastRoutesFailureWithASlowOnesSuppressedIsToldByTheSlowOne() {
        val refused = ConnectException("Failed to connect to /2a00:1450:4001:80b::200e:443")
        refused.addSuppressed(SocketTimeoutException("Read timed out"))
        assertEquals(ConnectionErrors.TIMED_OUT, ConnectionErrors.describe(IOException(refused)))

        val unreachable = ConnectException("ENETUNREACH (Network is unreachable)")
        unreachable.addSuppressed(SSLHandshakeException("Connection closed by peer"))
        assertEquals(ConnectionErrors.TLS_FAILED, ConnectionErrors.describe(unreachable))

        val bothRefused = ConnectException("ECONNREFUSED")
        bothRefused.addSuppressed(ConnectException("ECONNREFUSED"))
        assertEquals(ConnectionErrors.REFUSED, ConnectionErrors.describe(bothRefused))
    }

    /**
     * Wrapped as each layer throws it: OkHttpManager's IllegalStateException, the player's IOException
     */
    @Test
    fun aWrappedOneIsToldByItsCause() {
        assertTrue(
            ConnectionErrors.isConnectionError(
                IllegalStateException(
                    "Interrupted OkHttp request",
                    IOException(ConnectException("ECONNREFUSED"))
                )
            )
        )
    }

    /**
     * The host of the request OkHttpManager names in its exception: BotGuard's interpreter, from www.google.com, failed TLS for days
     * while YouTube played (N888ND4C)
     */
    @Test
    fun theHostOfTheFailedRequestIsTold() {
        val interpreter = IllegalStateException(
            "Interrupted OkHttp request to https://www.google.com/js/th/Q7CpzE9Q6U_GxQJJIXImOSZigJcC3wnpAZVIVfECCbU.js",
            SSLHandshakeException("Connection closed by peer")
        )

        assertEquals("www.google.com", ConnectionErrors.hostOf(interpreter))
        assertEquals("www.google.com", ConnectionErrors.hostOf(RuntimeException(interpreter)))
        assertEquals(ConnectionErrors.TLS_FAILED + " (www.google.com)", ConnectionErrors.describeWithHost(interpreter))
        // No URL named: the failure alone
        assertNull(ConnectionErrors.hostOf(SSLHandshakeException("Connection closed by peer")))
        assertEquals(ConnectionErrors.TLS_FAILED, ConnectionErrors.describeWithHost(SSLHandshakeException("Connection closed by peer")))
        // Not a connection's: nothing
        assertNull(ConnectionErrors.describeWithHost(IllegalStateException("Interrupted OkHttp request to https://www.google.com/")))
    }

    /**
     * Cronet's, by its error code: the player's request on a Wi-Fi that dropped (3TKGJY3Z #3: ERR_INTERNET_DISCONNECTED, wrapped by the
     * player's data source)
     */
    @Test
    fun aCronetFailureIsToldByItsErrorCode() {
        assertEquals(
            ConnectionErrors.DISCONNECTED,
            ConnectionErrors.describe(IOException(cronet(NetworkException.ERROR_INTERNET_DISCONNECTED)))
        )
        assertEquals(ConnectionErrors.NO_ADDRESS, ConnectionErrors.describe(cronet(NetworkException.ERROR_HOSTNAME_NOT_RESOLVED)))
        assertEquals(ConnectionErrors.TIMED_OUT, ConnectionErrors.describe(cronet(NetworkException.ERROR_TIMED_OUT)))
        assertEquals(ConnectionErrors.TIMED_OUT, ConnectionErrors.describe(cronet(NetworkException.ERROR_CONNECTION_TIMED_OUT)))
        assertEquals(ConnectionErrors.REFUSED, ConnectionErrors.describe(cronet(NetworkException.ERROR_CONNECTION_REFUSED)))
        assertEquals(ConnectionErrors.UNREACHABLE, ConnectionErrors.describe(cronet(NetworkException.ERROR_ADDRESS_UNREACHABLE)))
        assertEquals(ConnectionErrors.BROKEN, ConnectionErrors.describe(cronet(NetworkException.ERROR_CONNECTION_RESET)))
        assertEquals(ConnectionErrors.BROKEN, ConnectionErrors.describe(cronet(NetworkException.ERROR_CONNECTION_CLOSED)))
        assertEquals(ConnectionErrors.BROKEN, ConnectionErrors.describe(cronet(NetworkException.ERROR_NETWORK_CHANGED)))
    }

    /**
     * QUIC's protocol, or another error of Cronet's: the engine's, another engine may not have it (e.g. a network that blocks QUIC)
     */
    @Test
    fun aCronetProtocolFailureIsntTheConnections() {
        assertNull(ConnectionErrors.describe(cronet(NetworkException.ERROR_QUIC_PROTOCOL_FAILED)))
        assertNull(ConnectionErrors.describe(cronet(NetworkException.ERROR_OTHER)))
    }

    /**
     * Cancelled, by the app (an interrupted thread, a closed socket): not the network's
     */
    @Test
    fun aCancelledOneIsntTheConnections() {
        assertNull(ConnectionErrors.describe(InterruptedIOException("interrupted")))
        assertNull(ConnectionErrors.describe(SocketException("Socket closed")))
    }

    /**
     * An answer of the server, or what was in it
     */
    @Test
    fun anAnswerIsntTheConnections() {
        assertFalse(ConnectionErrors.isConnectionError(IllegalStateException("Unexpected token")))
        assertFalse(ConnectionErrors.isConnectionError(IOException("Response code: 403")))
        assertFalse(ConnectionErrors.isConnectionError(null))
    }

    private companion object {
        /**
         * As Cronet's request reports it (see CronetUrlRequest#onError)
         */
        private fun cronet(errorCode: Int): NetworkException = object : NetworkException("Exception in CronetUrlRequest: ErrorCode=$errorCode", null) {
            override fun getErrorCode(): Int = errorCode

            override fun getCronetInternalErrorCode(): Int = 0

            override fun immediatelyRetryable(): Boolean = false
        }
    }
}
