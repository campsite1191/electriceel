package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.SocketTimeoutException
import java.util.ArrayDeque
import java.util.Collections
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Protocol

/**
 * The read timeout of the media's requests, fitted to the path. Short at first, so a request that hangs at a start is tried again before
 * the long buffering's 20 s (see PlayerMediaSourceFactory#SABR_READ_TIMEOUT_MS). After a request timed out, or an answer came at half the
 * short limit or later, the requests get the long one for KEEP_MS: 8NH2G7GE's start took 57 s on a slow path, four answers cut at 4.0 s
 * where the next ones came at 3.8-4.0 s, each retry paying another 2-8 s connect. The SABR init retry's wait goes by the answers' times
 * too (see #getInitRetryMs): the China paths' answers came in 2-3 s, and the 2.5 s retry sent each init twice. Not a timeout of a
 * connection never made (its connect or TLS handshake): a path that blocks some handshakes lets a new connection through, and a longer
 * wait only makes each blocked one cost 12 s (see #onError).
 */
object AdaptiveReadTimeout {
    /**
     * The long limit, of a slow path
     */
    const val STRETCHED_MS = 12_000

    /**
     * After the last slow answer or timeout, the requests get the long limit this long
     */
    @JvmField
    val KEEP_MS = 5 * 60 * 1_000L

    /**
     * The answers' times the SABR init retry goes by (see #getInitRetryMs)
     */
    private const val MAX_OPENS = 8
    private const val MAX_INIT_RETRY_MS = 8_000L
    private val openMs = ArrayDeque<Long>()

    /**
     * A media request's connection this slow to connect, or slower, is a slow path's (see #onConnected): half the short limit
     */
    @JvmField
    val SLOW_CONNECT_MS = 2_000L

    /**
     * The elapsed realtime of the last slow answer or timeout, -1 for none
     */
    private var slowAtMs = -1L

    /**
     * The elapsed realtime of the last slow connect (see #onConnected), -1 for none
     */
    private var slowConnectAtMs = -1L

    @JvmField
    @VisibleForTesting
    var clock: Clock = Clock { SystemClock.elapsedRealtime() }

    /**
     * Of the OkHttp call opening on this thread (see Connections' listener): false from its start, or a connect of its, till its request
     * is sent, true once it is (a connection was made, and its answer is waited for). Null for a source whose engine tells neither (Cronet,
     * the default one): its timeout is read from the exception (see #isConnectionNotMade).
     */
    private val isSent = ThreadLocal<Boolean>()

    /**
     * Where a timeout before the connection was made came (see #getTimeoutPhase)
     */
    const val TIMEOUT_CONNECT = "connect"
    const val TIMEOUT_TLS = "TLS handshake"

    /**
     * The OkHttp [EventListener] that keeps this timeout's connection state: when a call begins and connects, and when its
     * request is sent.
     */
    @JvmField
    val LISTENER: EventListener.Factory = EventListener.Factory { _ ->
        object : EventListener() {
            private var connectStartMs = -1L

            override fun callStart(call: Call) {
                connectStartMs = -1
                onCallConnecting()
            }

            override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
                // A retry of the call on a new connection after a request sent on a pooled one that broke
                onCallConnecting()

                if (connectStartMs < 0) {
                    connectStartMs = SystemClock.elapsedRealtime()
                }
            }

            override fun connectEnd(
                call: Call,
                inetSocketAddress: InetSocketAddress,
                proxy: Proxy,
                protocol: Protocol?
            ) {
                // A slow path's: the requests after it wait longer for their answers, and keep their connection
                if (connectStartMs >= 0) {
                    onConnected(SystemClock.elapsedRealtime() - connectStartMs)
                    connectStartMs = -1
                }
            }

            override fun requestHeadersStart(call: Call) {
                // Its connection was made: a timeout from now is its answer's
                onRequestSent()
            }
        }
    }

    @VisibleForTesting
    fun interface Clock {
        fun now(): Long
    }

    /**
     * Requests get the long limit now
     */
    @JvmStatic
    @Synchronized
    fun isStretched(): Boolean = slowAtMs >= 0 && clock.now() - slowAtMs <= KEEP_MS

    /**
     * A request's answer (its headers) came this long after it was made, with the short limit given
     */
    @Synchronized
    fun onOpened(openMs: Long, shortLimitMs: Int) {
        this.openMs.addLast(openMs)

        if (this.openMs.size > MAX_OPENS) {
            this.openMs.removeFirst()
        }

        if (openMs >= shortLimitMs / 2) {
            slowAtMs = clock.now()
        }
    }

    /**
     * A request timed out waiting for its answer or its body, on a connection that was made
     */
    @Synchronized
    fun onTimedOut() {
        slowAtMs = clock.now()
    }

    /**
     * An OkHttp call began on this thread, or began a connect: its request isn't sent yet (see Connections' listener)
     */
    @JvmStatic
    fun onCallConnecting() {
        isSent.set(false)
    }

    /**
     * The OkHttp call's request was sent on its connection: what's waited for from now is its answer (see Connections' listener)
     */
    @JvmStatic
    fun onRequestSent() {
        isSent.set(true)
    }

    /**
     * The timeout came before a connection was made: a connect or a TLS handshake that never finished. Of the OkHttp calls, the listener
     * tells (see #isSent). Of the default engine's, its exception: "connect timed out", or a read timeout thrown inside the TLS handshake.
     * 6F45BBA7: 14 handshakes timed out at 12.0-12.3 s under the long limit, where each one that went through took 61-493 ms; 7GQ6ESED's
     * starts took 9.1 s under the short limit and 30-38 s under the long one, on the same network minutes apart; 02RM5P3H 6.7 s and 35 s.
     *
     * @param isSent the listener's (see #isSent), null for an engine that tells nothing
     */
    @JvmStatic
    @VisibleForTesting
    fun isConnectionNotMade(e: IOException, isSent: Boolean?): Boolean {
        if (isSent != null) {
            return !isSent
        }

        return getTimeoutPhase(e) != null
    }

    /**
     * Of a timeout before its connection was made, as its exception tells it: TIMEOUT_CONNECT ("connect timed out", or one thrown in the
     * socket's connect), TIMEOUT_TLS (a read timeout thrown in the TLS handshake). Null for another timeout (its answer's, its body's),
     * and for an error that isn't one.
     */
    @JvmStatic
    fun getTimeoutPhase(e: IOException): String? {
        var cause: Throwable? = e
        while (cause != null) {
            if (cause is SocketTimeoutException) {
                val message = cause.message

                if (message != null && (message.startsWith("connect timed out") || message.startsWith("failed to connect"))) {
                    return TIMEOUT_CONNECT
                }

                for (frame in cause.stackTrace) {
                    val method = frame.methodName

                    if (method.contains("Handshake") || method == "connectTls") {
                        return TIMEOUT_TLS
                    }

                    if (method == "connectSocket") {
                        return TIMEOUT_CONNECT
                    }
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
     * A media request's connection connected this long after its first address was tried (see Connections): SLOW_CONNECT_MS or more is a
     * slow path's, and the requests after it get the long limit. Z6EFKABX 17:05:09: connects of 2.8-4.2 s at a start, then three answers
     * cut at 4.0 s, each opened before the first of them timed out, which alone gave the long limit.
     */
    @JvmStatic
    @Synchronized
    fun onConnected(connectMs: Long) {
        if (connectMs >= SLOW_CONNECT_MS) {
            slowAtMs = clock.now()
            slowConnectAtMs = slowAtMs
        }
    }

    /**
     * A connection took SLOW_CONNECT_MS or more in the last KEEP_MS: a new one costs more than reading a segment (see
     * SabrExtractorInput#setInitReadPolicy)
     */
    @JvmStatic
    @Synchronized
    fun isConnectSlow(): Boolean = slowConnectAtMs >= 0 && clock.now() - slowConnectAtMs <= KEEP_MS

    /**
     * How long a SABR init request's first try is waited for before it's sent again (see SabrInitRetryDataSource): the shortest given,
     * or twice the median of the last answers' times when that's longer, MAX_INIT_RETRY_MS at most
     */
    @JvmStatic
    @Synchronized
    fun getInitRetryMs(shortestMs: Long): Long {
        if (openMs.isEmpty()) {
            return shortestMs
        }

        val sorted = ArrayList(openMs)
        Collections.sort(sorted)
        val medianMs = sorted[sorted.size / 2]

        return maxOf(shortestMs, minOf(MAX_INIT_RETRY_MS, medianMs * 2))
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun reset() {
        openMs.clear()
        slowAtMs = -1
        slowConnectAtMs = -1
    }

    /**
     * Each request of a source opened with the short or the long limit, as the path's been lately
     *
     * @param shortSource of the short limit
     * @param longSource of STRETCHED_MS
     */
    @JvmStatic
    fun wrap(shortSource: DataSource.Factory, longSource: DataSource.Factory, shortLimitMs: Int): DataSource.Factory =
        DataSource.Factory { Source(shortSource.createDataSource(), longSource.createDataSource(), shortLimitMs) }

    private class Source(
        private val shortSource: DataSource,
        private val longSource: DataSource,
        private val shortLimitMs: Int
    ) : DataSource {
        private var opened: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            shortSource.addTransferListener(transferListener)
            longSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val isStretched = isStretched()
            val source = if (isStretched) longSource else shortSource
            opened = source
            val startMs = clock.now()
            isSent.set(null)

            try {
                val length = source.open(dataSpec)
                // With the long limit too: a slow answer says it's still needed
                onOpened(clock.now() - startMs, shortLimitMs)

                return length
            } catch (e: IOException) {
                onError(e, isConnectionNotMade(e, isSent.get()))
                throw e
            } finally {
                isSent.remove()
            }
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            val source = opened ?: throw IOException("Not opened")

            try {
                return source.read(buffer, offset, readLength)
            } catch (e: IOException) {
                // Its body's: the connection was made
                onError(e, false)
                throw e
            }
        }

        override fun getUri(): Uri? = opened?.getUri()

        override fun getResponseHeaders(): Map<String, List<String>> =
            opened?.getResponseHeaders() ?: Collections.emptyMap()

        override fun close() {
            val source = opened
            opened = null

            source?.close()
        }

        /**
         * @param isConnectionNotMade the timeout was its connect's or its TLS handshake's (see #isConnectionNotMade): the short limit stays
         */
        private fun onError(e: IOException, isConnectionNotMade: Boolean) {
            if (!isConnectionNotMade && ConnectionErrors.TIMED_OUT == ConnectionErrors.describe(e)) {
                onTimedOut()
            }
        }
    }
}
