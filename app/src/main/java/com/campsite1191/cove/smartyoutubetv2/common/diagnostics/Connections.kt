package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.net.Uri
import android.os.SystemClock
import android.text.TextUtils

import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.upstream.Loader
import androidx.media3.exoplayer.upstream.ParsingLoadable

import com.campsite1191.cove.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.AdaptiveReadTimeout
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CurrentLoad

import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Protocol

import org.chromium.net.CronetException
import org.chromium.net.NetworkException
import org.chromium.net.QuicException
import org.chromium.net.RequestFinishedInfo
import org.chromium.net.UrlResponseInfo

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URISyntaxException
import java.net.UnknownHostException
import java.util.ArrayDeque
import java.util.ArrayList
import java.util.Date
import java.util.Locale

import javax.net.ssl.SSLException

/**
 * The connections the player's OkHttp client opened, from the name's lookup to the connection being ready (with the lookup's time and
 * each address tried in their detail), and its requests that waited long for their answer, from being sent to its first byte. A
 * segment that took long with no response in its time was slow to come, one with a long response waited for the server. The other
 * engines' requests are timed whole, from being made to their answer's headers, connect included (see timeOpenings), Cronet's with
 * where that time went once they ended (see onRequestFinished). Each names the load it's of, e.g. the video's init chunk (see
 * describeLoad). Any thread: OkHttp's, Cronet's and the loaders'.
 */
class Connections private constructor() {
    /**
     * What the player's new connections since it was prepared say of their name's lookup (see getLookup)
     */
    enum class Lookup {
        /**
         * None ended, or none made by OkHttp (the default and Cronet engines tell nothing of their connections, see timeOpenings):
         * nothing to tell
         */
        UNKNOWN,

        /**
         * One connected: the lookup gave an address that answers. A hang isn't the DNS's.
         */
        WORKING,

        /**
         * Each one that ended failed in its lookup, or at every address it gave, or one's lookup has gone on with no answer (see
         * LOOKUP_STUCK_MS): the DNS can be what fails (or the network: told by the formats' fetch, which connected)
         */
        FAILING
    }

    /**
     * A new connection: its name's lookup, then each address tried till one connects. OkHttp tries the next when one fails (e.g. after
     * the connect timeout), and 250 ms into one that hasn't connected yet. Its fields change on OkHttp's threads (an attempt has its
     * own), and are read by take: under the class's lock.
     */
    @VisibleForTesting
    internal class Connection(@JvmField val startMs: Long, @JvmField val load: String?) {
        @JvmField
        var endMs = -1L
        @JvmField
        var isDnsStarted = false
        /**
         * The name's lookup ended, -1 for none or one going on
         */
        @JvmField
        var dnsEndMs = -1L
        /**
         * The addresses tried, in the order they were: e.g. "IPv4 timed out after 5000 ms", "IPv6 70 ms". They can overlap: OkHttp 5
         * starts the next 250 ms into one whose TCP connect hasn't ended yet (fast fallback). Its TLS handshake isn't raced: one that
         * hangs there holds the next one back till the read timeout (see Attempt#tlsStartMs).
         */
        @JvmField
        val attempts: MutableList<Attempt> = ArrayList(2)
        /**
         * The server's name, only to number it as the video's (see FormatAttempts#getHostNumber): it isn't recorded
         */
        @JvmField
        var host: String? = null
        /**
         * Of a slow lookup (see HOST_RECENCY_DNS_MS): when the name was looked up before, e.g. "host seen 2 h ago" (see HostRecency).
         * Null for a fast one, or when not known.
         */
        @JvmField
        var hostRecency: String? = null
        /**
         * What its server's media network did before it began, e.g. "network failed 6 min ago" (see MediaNetworks), null for nothing
         * kept
         */
        @JvmField
        var networkHistory: String? = null
        /**
         * What it agreed on with the server, once connected: e.g. HTTP/1.1, where a response closed before its end loses the connection
         */
        @JvmField
        var protocol: Protocol? = null
        /**
         * Its call was cancelled (e.g. a seek's): where it ended (its lookup, an address) says nothing of them (see getLookup)
         */
        @JvmField
        var isCancelled = false
        /**
         * Its call took a connection from the pool after its lookup, one another call opened meanwhile: no address of its own connected
         * (see Listener#connectionAcquired)
         */
        @JvmField
        var isPooled = false

        /**
         * E.g. "video init chunk, server 1, DNS 2 ms, IPv4 70 ms, h2", "audio chunk, DNS 5003 ms, IPv4 68 ms, http/1.1", "DNS 1 ms,
         * IPv4 (at 1 ms) timed out after 5000 ms, IPv6 (at 5001 ms) 70 ms" (its load not known), "video init chunk, DNS 840 ms, pooled,
         * http/1.1". With "still going" for one that hasn't ended, after what it's at: "DNS, still going", "DNS 2 ms, IPv4, still
         * going". Null for nothing known.
         *
         * @param hostNumber of its server among the video's (see FormatAttempts#getHostNumber), -1 for one not known
         */
        fun describe(isGoing: Boolean, hostNumber: Int): String? {
            val parts = ArrayList<String>(attempts.size + 5)

            if (load != null) {
                parts.add(load)
            }

            if (hostNumber > 0) {
                parts.add("server $hostNumber")
            }

            networkHistory?.let { parts.add(it) }

            // Its load and its server say nothing of the connection itself
            val named = parts.size

            if (dnsEndMs >= 0) {
                parts.add("DNS " + (dnsEndMs - startMs) + " ms")

                hostRecency?.let { parts.add(it) }
            } else if (isDnsStarted) {
                // Ended in its lookup: the name didn't resolve (OkHttp tells no end of a lookup that fails)
                parts.add(if (isGoing) "DNS" else "DNS failed after " + (endMs - startMs) + " ms")
            }

            // When each began tells a race from a sequence: W6k1qMUmzJs (MD8RQZM2) tried IPv4 only once IPv6 gave up 4 s in, and its
            // rows read the same as a race would have
            val isSeveral = attempts.size > 1

            for (attempt in attempts) {
                parts.add(attempt.describe(if (isSeveral) startMs else -1L))
            }

            if (isPooled) {
                parts.add(POOLED)
            }

            protocol?.let { parts.add(it.toString()) }

            if (isGoing) {
                parts.add(VideoStarts.DETAIL_GOING)
            }

            return if (parts.size > named) TextUtils.join(", ", parts) else load
        }
    }

    /**
     * A request that waited for its answer: a response (from being sent to its first byte) or an opening (from being made to its
     * answer's headers). Its end changes under the class's lock.
     */
    @VisibleForTesting
    internal class TimedRequest(@JvmField val startMs: Long, @JvmField var endMs: Long, @JvmField val load: String?,
                                @JvmField val url: String?) {
        /**
         * Why its answer didn't come, e.g. "timed out" (see describeFailure), null for one that came or waits
         */
        @JvmField
        var failure: String? = null
        /**
         * Of an opening on Cronet: where its time went once its request ended, e.g. "DNS 2 ms, connect 70 ms (TLS 45 ms), h2, response
         * 230 ms" (see describeTimings). Null till then, and on the other engines.
         */
        @JvmField
        var timings: String? = null
        /**
         * Of an opening: what its server's media network did before it was made, e.g. "network redirected 40 s ago" (see
         * MediaNetworks), null for nothing kept
         */
        @JvmField
        var networkHistory: String? = null
        /**
         * Of an opening: when its body was done with (the load closed it), -1 till then, and the bytes read of it
         */
        @JvmField
        var bodyEndMs = -1L
        /**
         * Counted on the load's thread alone, for each read: no lock
         */
        @Volatile
        @JvmField
        var bodyBytes = 0L

        constructor(startMs: Long, endMs: Long, load: String?) : this(startMs, endMs, load, null)
    }

    /**
     * An address tried. Its end changes under the class's lock.
     */
    internal class Attempt(@JvmField val address: InetSocketAddress, @JvmField val family: String,
                           @JvmField val startMs: Long) {
        @JvmField
        var endMs = -1L
        /**
         * Why it didn't connect, e.g. "timed out", null for one that did or is going
         */
        @JvmField
        var failure: String? = null
        /**
         * Its TCP connect ended and its TLS handshake began then, -1 for not known (one not there, or another address going too: which of
         * them got there isn't told). A failure from then on is the handshake's, which OkHttp's fast fallback doesn't race: it waits the
         * read timeout (W6k1qMUmzJs, MD8RQZM2: "IPv6 timed out after 4026 ms", the SABR loads' 4 s, not the 5 s connect timeout, and
         * only then IPv4).
         */
        @JvmField
        var tlsStartMs = -1L
        /**
         * Its TLS handshake began with the requests' long read limit (see AdaptiveReadTimeout#isStretched): a handshake that times out
         * waits the read timeout, 4 s (the SABR loads' short one) or 12 s. DMSTNYZ2, XJHG3WD3: handshakes cut at 4 s and at 12 s, and
         * which limit ended each wasn't told.
         */
        @JvmField
        var isTlsLongLimit = false

        /**
         * E.g. "IPv4 70 ms", "IPv6 timed out after 5000 ms", "IPv6 TLS timed out after 4026 ms (short limit)", just "IPv4" for one
         * going. With when it began, for one of several: "IPv6 (at 43 ms) TLS timed out after 4026 ms (short limit)", "IPv4 (at 4069 ms)
         * 1050 ms".
         *
         * @param connectionStartMs of its connection, -1 to leave when it began out
         */
        fun describe(connectionStartMs: Long): String {
            val name = if (connectionStartMs >= 0) family + " (at " + (startMs - connectionStartMs) + " ms)" else family

            if (endMs < 0) {
                return name
            }

            val durationMs = endMs - startMs
            val failure = this.failure

            if (failure == null) {
                return "$name $durationMs ms"
            }

            val failed = if (tlsStartMs >= 0 && !failure.startsWith("TLS")) "TLS $failure" else failure
            // Which read limit the handshake waited out
            val limit = if (tlsStartMs >= 0 && ConnectionErrors.TIMED_OUT == failure)
                (if (isTlsLongLimit) " (long limit)" else " (short limit)") else ""

            return "$name $failed after $durationMs ms$limit"
        }
    }

    /**
     * Of a call. Its dead ends count: they're the time it took to connect.
     */
    private class Listener(private val mLoad: String?) : EventListener() {
        @Volatile
        private var mConnection: Connection? = null
        @Volatile
        private var mResponse: TimedRequest? = null
        /**
         * When its first address was tried (elapsed realtime), -1 before: its dead ends count (see AdaptiveReadTimeout#onConnected)
         */
        @Volatile
        private var mConnectStartMs = -1L

        private fun onStart(call: Call) {
            if (mConnection == null) {
                val connection = add(sClock.now(), -1, mLoad)
                mConnection = connection
                val host = call.request().url.host
                // Out of the lock: the first one reads the networks kept (see MediaNetworks). As it was before this connection.
                setHost(connection, host, MediaNetworks.describe(host))
            }
        }

        private fun onEnd() {
            val connection = mConnection

            if (connection != null) {
                end(connection)
                mConnection = null
            }
        }

        private fun onResponseEnd() {
            onResponseEnd(null)
        }

        /**
         * @param failure why its answer didn't come, null for one that did
         */
        private fun onResponseEnd(failure: IOException?) {
            val response = mResponse

            if (response != null) {
                end(response, failure)
                mResponse = null
            }
        }

        /**
         * On the thread that opens the request (see AdaptiveReadTimeout#onCallConnecting): a timeout from now till its request is sent is
         * a connection's that wasn't made
         */
        override fun callStart(call: Call) {
            AdaptiveReadTimeout.onCallConnecting()
        }

        override fun dnsStart(call: Call, domainName: String) {
            onStart(call)
            startDns(mConnection!!)
        }

        override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
            val connection = mConnection

            if (connection != null) {
                // Out of the lock: the first one reads the names kept (see HostRecency)
                endDns(connection, HostRecency.onLookup(domainName))
            }
        }

        override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
            onStart(call)
            startAttempt(mConnection!!, inetSocketAddress)
            // A retry of the call on a new connection after a request sent on a pooled one that broke
            AdaptiveReadTimeout.onCallConnecting()

            if (mConnectStartMs < 0) {
                mConnectStartMs = SystemClock.elapsedRealtime()
            }
        }

        /**
         * OkHttp tries the next address, if there's one
         */
        override fun connectFailed(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?,
                                   ioe: IOException) {
            val connection = mConnection

            if (connection != null) {
                endAttempt(connection, inetSocketAddress, describeFailure(ioe))
            }
        }

        override fun secureConnectStart(call: Call) {
            val connection = mConnection

            if (connection != null) {
                // Out of the lock: the read limit's own
                startTls(connection, AdaptiveReadTimeout.isStretched())
            }
        }

        override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) {
            val connection = mConnection

            if (connection != null) {
                setProtocol(connection, protocol)
                endAttempt(connection, inetSocketAddress, null)
            }

            // A slow path's: the requests after it wait longer for their answers, and keep their connection (see AdaptiveReadTimeout)
            if (mConnectStartMs >= 0) {
                AdaptiveReadTimeout.onConnected(SystemClock.elapsedRealtime() - mConnectStartMs)
                mConnectStartMs = -1
            }

            onEnd()
        }

        /**
         * Told after connectEnd of a connection the call opened, which ended it. One that hasn't ended is the pool's: another call opened
         * it while this one looked the name up (93HXRTB5 G0s4r2KS3ok: the video init chunk's "connect 1474 ms" was a lookup of 840 ms,
         * then the audio init chunk's connection, its request sent 1 ms later; it ran to the call's end), or while its own addresses
         * were being tried.
         */
        override fun connectionAcquired(call: Call, connection: okhttp3.Connection) {
            val timed = mConnection

            if (timed != null) {
                endPooled(timed, connection.protocol())
                mConnection = null
            }
        }

        /**
         * A follow-up of the call (e.g. a redirect) ends the response before: its body isn't read
         */
        override fun requestHeadersStart(call: Call) {
            // Its connection was made: a timeout from now is its answer's (see AdaptiveReadTimeout#onRequestSent)
            AdaptiveReadTimeout.onRequestSent()
            onResponseEnd()
            mResponse = addResponse(sClock.now(), -1, mLoad)
        }

        /**
         * Told after the first read of the body returned (OkHttp 4): its first byte came
         */
        override fun responseBodyStart(call: Call) {
            onResponseEnd()
        }

        override fun requestFailed(call: Call, ioe: IOException) {
            onResponseEnd(ioe)
        }

        /**
         * E.g. its headers timed out (S4PGCB6X: a video chunk's "response 4002" twice, OkHttp's read timeout)
         */
        override fun responseFailed(call: Call, ioe: IOException) {
            onResponseEnd(ioe)
        }

        override fun callEnd(call: Call) {
            onEnd()
            onResponseEnd()
        }

        override fun callFailed(call: Call, ioe: IOException) {
            val connection = mConnection

            if (connection != null && FAILURE_CANCELLED == describeFailure(ioe)) {
                setCancelled(connection)
            }

            onEnd()
            onResponseEnd(ioe)
        }
    }

    companion object {
        /**
         * The last ones: a start only needs the ones since it was prepared
         */
        internal const val MAX_CONNECTIONS = 8
        /**
         * A start has a request for each first segment, and more while it buffers
         */
        internal const val MAX_RESPONSES = 16
        /**
         * Shorter, a response says nothing more than none: the server answered at once. Each request of a start's buffering shown, its
         * segments' rows went past what the graph shows (see StartGraphView#MAX_ROWS).
         */
        internal const val MIN_RESPONSE_MS = 200L
        /**
         * An opening's body this slow after its headers, and this small, was held back by its server (see describeHeldBody)
         */
        internal const val HELD_BODY_MS = 1_000L
        /**
         * A lookup this slow or slower says when its name was looked up before (see HostRecency): a cached one is quick whatever it was
         */
        internal const val HOST_RECENCY_DNS_MS = 100L
        internal const val HELD_BODY_MAX_BYTES = 64L * 1024
        /**
         * Of an address given up on: another connected first, or the call was cancelled
         */
        internal const val FAILURE_CANCELLED = "cancelled"
        /**
         * A lookup still going this long is one that fails (see isLookupStuck): as long as an address that doesn't answer is given (the
         * connect timeout, see OkHttpCommons)
         */
        internal const val LOOKUP_STUCK_MS = 5_000L
        /**
         * Of a load (see describeLoad): the format's header, after its track, e.g. "video init chunk"
         */
        const val LOAD_INIT_CHUNK = "init chunk"
        /**
         * Of a load (see describeLoad): a segment of the media, after its track, e.g. "audio chunk"
         */
        const val LOAD_CHUNK = "chunk"
        /**
         * Of a load (see describeLoad): a DASH manifest or an HLS playlist
         */
        const val LOAD_MANIFEST = "manifest"
        /**
         * A subtitle file loaded whole, beside the streams (see SingleSampleMediaSource): until it's loaded, the merged source's buffered
         * position is its own, nothing (see MergingMediaPeriod), and a start waits for it
         */
        internal const val LOAD_SUBTITLE = "subtitle file"
        /**
         * What a subtitle load's name begins with (see describeLoad): its file, or its track's chunks
         */
        const val TRACK_SUBTITLE = "subtitle"
        /**
         * Package-private in ExoPlayer: told by its name
         */
        private const val SINGLE_SAMPLE_LOADABLE = "androidx.media3.exoplayer.source.SingleSampleMediaPeriod\$SourceLoadable"
        /**
         * Of a connection whose call took one from the pool after its lookup, no address tried (see Listener#connectionAcquired)
         */
        internal const val POOLED = "pooled"
        /**
         * Cronet starts a request as it's opened (see CronetDataSource#open): one of the same URL made further from an opening is another
         * (see onRequestFinished)
         */
        internal const val MAX_OPENING_MATCH_MS = 1_000L

        /**
         * How #getStuckConnection starts for a connection past its lookup, still connecting (its TLS handshake too)
         */
        const val STUCK_CONNECT = "connect "

        /**
         * Cronet's "unknown" or empty negotiated protocol (e.g. no ALPN, so HTTP/1.1): kept, not dropped. None of N888ND4C's 476 openings
         * told a protocol, 334 of them on a new connection, so whether HTTP/1.1 lost its connection after each SABR answer couldn't be told.
         */
        @VisibleForTesting
        internal const val UNKNOWN_PROTOCOL = "protocol unknown"

        /**
         * For the client of the player only: the API's connections aren't the video's. Each call is made on the thread of the load it's
         * of (e.g. OkHttpDataSource#open), and its listener with it: that's when the load is known.
         */
        @JvmField
        val LISTENER: EventListener.Factory = EventListener.Factory { Listener(describeLoad(CurrentLoad.getCurrentLoadable())) }

        private val sConnections = ArrayDeque<Connection>()
        private val sResponses = ArrayDeque<TimedRequest>()
        private val sOpenings = ArrayDeque<TimedRequest>()
        @VisibleForTesting
        @JvmField
        internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }
        /**
         * Cronet's metrics are dates (see onRequestFinished)
         */
        @VisibleForTesting
        @JvmField
        internal var sWallClock: VideoStarts.Clock = VideoStarts.Clock { System.currentTimeMillis() }
        /**
         * When the player was last prepared with a source, in the clock's time, -1 for not yet (see getLookup)
         */
        private var sPreparedMs = -1L

        /**
         * The player was prepared with a source (e.g. another video, or the same one again by a reload)
         */
        @JvmStatic
        @Synchronized
        fun onPrepare() {
            sPreparedMs = sClock.now()
        }

        /**
         * What the player's new connections since it was prepared say of their name's lookup. One cancelled (e.g. a seek's, or another
         * address that connected first) tells nothing.
         */
        @JvmStatic
        @Synchronized
        fun getLookup(): Lookup {
            var isFailing = false
            val nowMs = sClock.now()

            for (connection in sConnections) {
                if (connection.startMs < sPreparedMs) {
                    continue
                }

                if (isConnected(connection)) {
                    return Lookup.WORKING
                }

                isFailing = isFailing || isLookupFailed(connection) || isEveryAddressFailed(connection) || isLookupStuck(connection, nowMs)
            }

            return if (isFailing) Lookup.FAILING else Lookup.UNKNOWN
        }

        /**
         * Of the player's new connections since it was prepared, the oldest one still in its name's lookup or still connecting after
         * minMs, e.g. "DNS 9752 ms", "connect 5003 ms": null for none. A stall whose loads hang there is the network's, not the client's
         * (QYZPW0FN #3: lookups still going after 20 s, no load error yet, and the stall switched the client). Only OkHttp's are told.
         */
        @JvmStatic
        @Synchronized
        fun getStuckConnection(minMs: Long): String? {
            val now = sClock.now()
            var stuck: Connection? = null

            for (connection in sConnections) {
                if (connection.startMs < sPreparedMs || connection.endMs >= 0 || connection.isCancelled || isConnected(connection)
                        || now - connection.startMs < minMs) {
                    continue
                }

                val previous = stuck

                if (previous == null || connection.startMs < previous.startMs) {
                    stuck = connection
                }
            }

            val stuckConnection = stuck ?: return null
            val isInLookup = stuckConnection.isDnsStarted && stuckConnection.dnsEndMs < 0

            return (if (isInLookup) "DNS " else STUCK_CONNECT) + (now - stuckConnection.startMs) + " ms"
        }

        /**
         * Of the player's new connections since it was prepared, the oldest one still connecting (its TLS handshake too, not its lookup) after
         * minMs, as the user is told of it: e.g. "timed out (rr1---sn-a.googlevideo.com)". Null for none, or its host not known.
         */
        @JvmStatic
        @Synchronized
        fun describeStuckConnect(minMs: Long): String? {
            val now = sClock.now()
            var stuck: Connection? = null

            for (connection in sConnections) {
                if (connection.startMs < sPreparedMs || connection.endMs >= 0 || connection.isCancelled || isConnected(connection)
                        || now - connection.startMs < minMs || connection.host == null
                        || connection.isDnsStarted && connection.dnsEndMs < 0) {
                    continue
                }

                val previous = stuck

                if (previous == null || connection.startMs < previous.startMs) {
                    stuck = connection
                }
            }

            val stuckConnection = stuck ?: return null

            return RetrofitHelper.withHost(ConnectionErrors.TIMED_OUT, stuckConnection.host)
        }

        /**
         * Of the player's new connections since it was prepared, an address that timed out connecting (its TLS handshake too), or a
         * connection still connecting past its lookup after minMs: a network that lets no connect through to the server (e.g. TLS to the
         * media servers filtered), which every client streams from. Not a reset nor a refusal: a host's, which another client may not ask
         * (V6Q9HA5D #3-#5).
         */
        @JvmStatic
        @Synchronized
        fun hasConnectTimeout(minMs: Long): Boolean {
            val now = sClock.now()

            for (connection in sConnections) {
                // One that connected after an address timed out (e.g. IPv6 broken, IPv4 then) got through
                if (connection.startMs < sPreparedMs || connection.isCancelled || isConnected(connection)) {
                    continue
                }

                for (attempt in connection.attempts) {
                    if (ConnectionErrors.TIMED_OUT == attempt.failure) {
                        return true
                    }
                }

                if (connection.endMs < 0 && !(connection.isDnsStarted && connection.dnsEndMs < 0)
                        && connection.attempts.isNotEmpty() && now - connection.startMs >= minMs) {
                    return true
                }
            }

            return false
        }

        private fun isConnected(connection: Connection): Boolean {
            for (attempt in connection.attempts) {
                if (attempt.endMs >= 0 && attempt.failure == null) {
                    return true
                }
            }

            return false
        }

        /**
         * It ended in its lookup: the name didn't resolve (OkHttp tells no end of a lookup that fails)
         */
        private fun isLookupFailed(connection: Connection): Boolean {
            return connection.endMs >= 0 && !connection.isCancelled && connection.isDnsStarted && connection.dnsEndMs < 0
        }

        /**
         * Its lookup has gone on this long with no answer: the name doesn't resolve, and the resolver hasn't said so yet. Going on, it told
         * nothing (QYZPW0FN: a reload's connections were at "DNS, still going" for 9.7 s when it was given up; the stall 26 s later, #3,
         * went by "unknown" and switched the client on a network that was down, and www.youtube.com didn't resolve 21 s after that).
         */
        private fun isLookupStuck(connection: Connection, nowMs: Long): Boolean {
            return connection.endMs < 0 && connection.isDnsStarted && connection.dnsEndMs < 0
                    && nowMs - connection.startMs >= LOOKUP_STUCK_MS
        }

        /**
         * It ended, each address the lookup gave tried and failed (not cancelled): none answers
         */
        private fun isEveryAddressFailed(connection: Connection): Boolean {
            if (connection.endMs < 0 || connection.isCancelled || connection.attempts.isEmpty()) {
                return false
            }

            for (attempt in connection.attempts) {
                if (attempt.endMs < 0 || attempt.failure == null || FAILURE_CANCELLED == attempt.failure) {
                    return false
                }
            }

            return true
        }

        @VisibleForTesting
        @JvmStatic
        @Synchronized
        internal fun add(startMs: Long, endMs: Long, load: String?): Connection {
            val connection = Connection(startMs, load)
            connection.endMs = endMs
            sConnections.addLast(connection)

            if (sConnections.size > MAX_CONNECTIONS) {
                sConnections.removeFirst()
            }

            return connection
        }

        @VisibleForTesting
        @JvmStatic
        @Synchronized
        internal fun addResponse(sentMs: Long, firstByteMs: Long, load: String?): TimedRequest {
            val response = TimedRequest(sentMs, firstByteMs, load)
            sResponses.addLast(response)

            if (sResponses.size > MAX_RESPONSES) {
                sResponses.removeFirst()
            }

            return response
        }

        /**
         * For the player's engines with no OkHttp client (the default one, Cronet): their connections and responses aren't told apart, a
         * request is timed whole, its open, from being made to its answer's headers. One that fails to open (e.g. a connect timeout) or is
         * cancelled ends then. Cronet tells where the time went once the request ended (see onRequestFinished).
         */
        @JvmStatic
        fun timeOpenings(dataSource: DataSource): DataSource {
            return OpeningTimer(dataSource, false)
        }

        /**
         * For the default engine, which tells nothing of where a request's time went (Cronet tells it once the request ended, see
         * onRequestFinished): its server's name is looked up first, timed, and the rest is its connect and response, e.g. "DNS 412 ms,
         * connect and response 230 ms". The engine's own lookup then finds it cached. 6Z4EERJW, 4SQY5Z3J, HEA368GM, K7VGXXJ8 and C09YGXD5's
         * slow openings on the default engine couldn't be put down to the DNS or the server.
         */
        @JvmStatic
        fun timeOpeningsWithLookup(dataSource: DataSource): DataSource {
            return OpeningTimer(dataSource, true)
        }

        @Synchronized
        private fun setOpeningTimings(opening: TimedRequest, timings: String) {
            opening.timings = timings
        }

        /**
         * @param url what it asks for, null for not known
         */
        @VisibleForTesting
        @JvmStatic
        internal fun addOpening(madeMs: Long, headersMs: Long, load: String?, url: String?): TimedRequest {
            return addOpening(madeMs, headersMs, load, url, null)
        }

        /**
         * @param networkHistory what its server's media network did before, e.g. "network failed 6 min ago" (see MediaNetworks), null for
         *                       nothing kept
         */
        @JvmStatic
        @Synchronized
        internal fun addOpening(madeMs: Long, headersMs: Long, load: String?, url: String?, networkHistory: String?): TimedRequest {
            val opening = TimedRequest(madeMs, headersMs, load, url)
            opening.networkHistory = networkHistory
            sOpenings.addLast(opening)

            if (sOpenings.size > MAX_RESPONSES) {
                sOpenings.removeFirst()
            }

            return opening
        }

        /**
         * A request of Cronet's ended (see CronetManager#setRequestFinishedListener in SharedModules), on its listener's thread: its
         * opening says where its time went, as OkHttp's connect rows do (WVE7ZKDD 11-24 01:57:39: both init chunks' openings took 5.08 s,
         * and nothing told the lookup from the connect or the server; NVHZS7YS: 0.47-0.72 s each). Told once the request ended, its body
         * read: an opening whose request still loads has none yet. The API's requests on the engine are none of the openings.
         */
        @JvmStatic
        fun onRequestFinished(info: RequestFinishedInfo) {
            val metrics = info.metrics
            val url = info.url

            if (metrics == null || url == null) {
                return
            }

            val response = info.responseInfo
            // A lookup made keeps its name's recency (see HostRecency), told when it was slow
            val dnsMs = if (metrics.socketReused) -1L else between(metrics.dnsStart, metrics.dnsEnd)
            val recency = if (dnsMs >= 0) HostRecency.onLookup(Uri.parse(url).host) else null
            var timings = describeTimings(metrics, response?.negotiatedProtocol,
                if (dnsMs >= HOST_RECENCY_DNS_MS) recency else null)
            // A failed one: why, and whether it was QUIC's (see describeCronetFailure)
            val exception = info.exception
            val failure = if (exception != null) describeCronetFailure(exception) else null

            if (failure != null) {
                timings = if (timings != null) timings + ", " + failure else failure
            }
            val madeAt = metrics.requestStart

            if (timings != null) {
                // Its metrics are dates: on the clock, as the openings are
                setTimings(url, if (madeAt != null) sClock.now() - (sWallClock.now() - madeAt.time) else -1, timings)
            }
        }

        /**
         * E.g. "DNS 2 ms, connect 70 ms (TLS 45 ms), h2, response 230 ms", "reused, h3, response 412 ms", "DNS 3 ms, connect" (one that
         * didn't connect). Cronet's connect has the TLS handshake in it. The response is from the request being sent to its answer's
         * headers: the server's wait and a round trip. Null for nothing known.
         *
         * @param protocol the one it agreed on with the server, e.g. h2, h3, http/1.1; "unknown" or empty when Cronet doesn't know it (see
         *                 UNKNOWN_PROTOCOL), null for none told
         */
        @VisibleForTesting
        @JvmStatic
        internal fun describeTimings(metrics: RequestFinishedInfo.Metrics, protocol: String?): String? {
            return describeTimings(metrics, protocol, null)
        }

        /**
         * @param hostRecency of its lookup, e.g. "host seen 2 h ago" (see HostRecency), null for none told
         */
        @VisibleForTesting
        @JvmStatic
        internal fun describeTimings(metrics: RequestFinishedInfo.Metrics, protocol: String?, hostRecency: String?): String? {
            val parts = ArrayList<String>(4)

            if (metrics.socketReused) {
                parts.add("reused")
            } else {
                val dnsMs = between(metrics.dnsStart, metrics.dnsEnd)

                if (dnsMs >= 0) {
                    parts.add("DNS $dnsMs ms")

                    if (hostRecency != null) {
                        parts.add(hostRecency)
                    }
                }

                if (metrics.connectStart != null) {
                    val connectMs = between(metrics.connectStart, metrics.connectEnd)
                    val tlsMs = between(metrics.sslStart, metrics.sslEnd)

                    // One that didn't connect: whether its TLS handshake began (ZCBK8EGT's openings said "timed out" only)
                    parts.add(if (connectMs < 0) (if (metrics.sslStart != null) "connect, TLS began" else "connect")
                            else if (tlsMs >= 0) "connect $connectMs ms (TLS $tlsMs ms)" else "connect $connectMs ms")
                }
            }

            if (protocol != null) {
                parts.add(if (TextUtils.isEmpty(protocol) || "unknown" == protocol) UNKNOWN_PROTOCOL else protocol)
            }

            val responseMs = between(metrics.sendingStart, metrics.responseStart)

            if (responseMs >= 0) {
                parts.add("response $responseMs ms")
            }

            return if (parts.isEmpty()) null else TextUtils.join(", ", parts)
        }

        /**
         * Of a request of Cronet's that failed, e.g. "failed: refused", "failed: QUIC protocol error": a network that blocks QUIC fails
         * Cronet's QUIC requests and not the others' TCP ones, and its openings said only "timed out" (ZCBK8EGT, N3DNK9GZ #1-#3). Cronet
         * doesn't tell the address of a request that failed.
         */
        @VisibleForTesting
        @JvmStatic
        internal fun describeCronetFailure(exception: CronetException): String {
            if (exception is QuicException) {
                val connection = ConnectionErrors.describe(exception)
                return "failed: QUIC" + (if (connection != null) " $connection" else " protocol error")
            }

            if (exception is NetworkException) {
                val connection = ConnectionErrors.describe(exception)
                return "failed: " + (if (connection != null) connection else "error " + exception.errorCode)
            }

            return "failed: " + exception.javaClass.simpleName
        }

        /**
         * -1 for one of them not known
         */
        private fun between(from: Date?, to: Date?): Long {
            return if (from != null && to != null) Math.max(0L, to.time - from.time) else -1
        }

        /**
         * To the opening of the URL made nearest the time, that has none yet
         *
         * @param madeMs when the request was made, in the clock's time, -1 for not known: the oldest one then
         */
        @VisibleForTesting
        @JvmStatic
        @Synchronized
        internal fun setTimings(url: String, madeMs: Long, timings: String) {
            var match: TimedRequest? = null

            for (opening in sOpenings) {
                if (opening.timings != null || url != opening.url) {
                    continue
                }

                if (madeMs < 0) {
                    match = opening
                    break
                }

                val offMs = Math.abs(opening.startMs - madeMs)
                val previous = match

                if (offMs <= MAX_OPENING_MATCH_MS && (previous == null || offMs < Math.abs(previous.startMs - madeMs))) {
                    match = opening
                }
            }

            match?.let { it.timings = timings }
        }

        /**
         * @param failure why its answer didn't come, null for one that did
         */
        @Synchronized
        private fun end(request: TimedRequest, failure: IOException?) {
            request.endMs = sClock.now()
            request.failure = if (failure != null) describeFailure(failure) else null
        }

        @Synchronized
        private fun endBody(request: TimedRequest) {
            if (request.bodyEndMs < 0) {
                request.bodyEndMs = sClock.now()
            }
        }

        @Synchronized
        private fun end(connection: Connection) {
            connection.endMs = sClock.now()
        }

        @Synchronized
        private fun setCancelled(connection: Connection) {
            connection.isCancelled = true
        }

        @Synchronized
        private fun setHost(connection: Connection, host: String, networkHistory: String?) {
            connection.host = host
            connection.networkHistory = networkHistory
        }

        @Synchronized
        private fun setProtocol(connection: Connection, protocol: Protocol?) {
            connection.protocol = protocol
        }

        @Synchronized
        private fun startDns(connection: Connection) {
            connection.isDnsStarted = true
        }

        /**
         * @param recency when its name was looked up before (see HostRecency), told on a slow lookup's row; null for not known
         */
        @Synchronized
        private fun endDns(connection: Connection, recency: String?) {
            connection.dnsEndMs = sClock.now()
            connection.hostRecency = if (connection.dnsEndMs - connection.startMs >= HOST_RECENCY_DNS_MS) recency else null
        }

        @Synchronized
        private fun startAttempt(connection: Connection, address: InetSocketAddress) {
            connection.attempts.add(Attempt(address, familyOf(address), sClock.now()))
        }

        /**
         * To the address going, when it's the only one: with several, which one's TCP connect won isn't told (OkHttp cancels the others
         * then, and may tell their end after)
         */
        @Synchronized
        private fun startTls(connection: Connection, isLongLimit: Boolean) {
            var going: Attempt? = null

            for (attempt in connection.attempts) {
                if (attempt.endMs < 0) {
                    if (going != null) {
                        return
                    }

                    going = attempt
                }
            }

            val attempt = going

            if (attempt != null) {
                attempt.tlsStartMs = sClock.now()
                attempt.isTlsLongLimit = isLongLimit
            }
        }

        /**
         * Its call took a connection from the pool: it ends now, the addresses still going given up on (OkHttp cancels them)
         */
        @Synchronized
        private fun endPooled(connection: Connection, protocol: Protocol?) {
            val nowMs = sClock.now()
            connection.isPooled = true
            connection.protocol = protocol
            connection.endMs = nowMs

            for (attempt in connection.attempts) {
                if (attempt.endMs < 0) {
                    attempt.endMs = nowMs
                    attempt.failure = FAILURE_CANCELLED
                }
            }
        }

        /**
         * Ends the last attempt going to the address. One that connected ends the others going: OkHttp cancels them, and may tell their
         * end only after this one's.
         *
         * @param failure why it didn't connect, e.g. "timed out", null for one that did
         */
        @Synchronized
        private fun endAttempt(connection: Connection, address: InetSocketAddress, failure: String?) {
            val nowMs = sClock.now()

            for (i in connection.attempts.size - 1 downTo 0) {
                val attempt = connection.attempts[i]

                if (attempt.endMs < 0 && attempt.address == address) {
                    attempt.endMs = nowMs
                    attempt.failure = failure
                    break
                }
            }

            if (failure != null) {
                return
            }

            for (attempt in connection.attempts) {
                if (attempt.endMs < 0) {
                    attempt.endMs = nowMs
                    attempt.failure = FAILURE_CANCELLED
                }
            }
        }

        /**
         * IPv4 or IPv6, "address" for one not resolved (e.g. behind a proxy), with its kind when it isn't a public one (see
         * describeAddressKind), e.g. "IPv4 loopback"
         */
        private fun familyOf(socketAddress: InetSocketAddress): String {
            val address = socketAddress.address
            val family = when {
                address is Inet6Address -> "IPv6"
                address is Inet4Address -> "IPv4"
                else -> "address"
            }
            val kind = if (address != null) describeAddressKind(address) else null

            return if (kind != null) "$family $kind" else family
        }

        /**
         * Of an address that isn't a public one, what it is, e.g. "loopback": a server's name looked up to it is the network's DNS answering
         * for the server (a filter's sinkhole), not the server refusing. N3DNK9GZ #6: redirector.googlevideo.com resolved to localhost, and
         * its requests were refused 5 times over 46 s; #1-#3, Cronet's openings refused in 4-24 ms, couldn't be told apart. Null for a
         * public one.
         */
        internal fun describeAddressKind(address: InetAddress): String? {
            if (address.isLoopbackAddress) {
                return "loopback"
            }

            if (address.isAnyLocalAddress) {
                return "unspecified"
            }

            if (address.isLinkLocalAddress) {
                return "link-local"
            }

            // fc00::/7, IPv6's private range, isn't site-local to Java
            if (address.isSiteLocalAddress || address is Inet6Address && (address.address[0].toInt() and 0xfe) == 0xfc) {
                return "private"
            }

            return null
        }

        /**
         * E.g. "timed out": the connect timeout (5 s, see OkHttpCommons) on an address that doesn't answer, or a response's read timeout.
         * Its causes too: an engine wraps it (e.g. Cronet's open in an OpenException).
         */
        private fun describeFailure(ioe: IOException): String {
            var cause: Throwable? = ioe

            while (cause != null && cause.cause !== cause) {
                if (cause is SocketTimeoutException) {
                    return "timed out"
                }

                // The load was cancelled (e.g. by a seek): its thread was interrupted. Cronet's is a class of its own, not java.io's (EY23XNK9
                // 19:07:40, 19:07:54 and WVE7ZKDD 00:30:36: the openings a restore seek cancelled said "failed").
                if (cause is InterruptedIOException) {
                    return FAILURE_CANCELLED
                }

                if (cause is NoRouteToHostException) {
                    return "unreachable"
                }

                if (cause is ConnectException) {
                    val message = cause.message
                    return if (message != null && message.contains("ENETUNREACH")) "unreachable" else "refused"
                }

                // E.g. "Trust anchor for certification path not found": something else answered for the server
                if (cause is SSLException) {
                    return "TLS failed"
                }

                cause = cause.cause
            }

            val message = ioe.message

            // OkHttp closes the socket of an attempt it cancels ("Socket closed"), or stops one not started yet ("canceled"). Not a
            // handshake's "Connection closed by peer": the server ended that one.
            if ("canceled".equals(message, ignoreCase = true)
                    || ioe is SocketException && ("Socket closed" == message || "Socket is closed" == message)) {
                return FAILURE_CANCELLED
            }

            return "failed"
        }

        /**
         * The ones between the times, cut to them, as stages of a start's buffering (in the clock's time). One still connecting is
         * what a stuck start waits for, so it's there too.
         */
        @JvmStatic
        @Synchronized
        fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage> {
            val result = ArrayList<VideoStart.Stage>()

            for (connection in sConnections) {
                val startMs = Math.max(connection.startMs, fromMs)
                val isGoing = connection.endMs < 0
                val endMs = if (isGoing) toMs else Math.min(connection.endMs, toMs)

                if (endMs - startMs >= 1) {
                    result.add(VideoStart.Stage(VideoStarts.STAGE_CONNECT,
                        connection.describe(isGoing, FormatAttempts.getHostNumber(connection.host)), 1, startMs, endMs))
                }
            }

            addRequests(result, sResponses, VideoStarts.STAGE_RESPONSE, fromMs, toMs)
            addRequests(result, sOpenings, VideoStarts.STAGE_OPENING, fromMs, toMs)

            return result
        }

        /**
         * The ones that waited long (see MIN_RESPONSE_MS), and the ones that failed: one cancelled isn't (e.g. a seek's), and says so when
         * it waited long
         */
        private fun addRequests(result: MutableList<VideoStart.Stage>, requests: ArrayDeque<TimedRequest>, name: String, fromMs: Long,
                                toMs: Long) {
            for (request in requests) {
                // Made before, it's of the source before (e.g. the video before's)
                if (request.startMs < fromMs) {
                    continue
                }

                val isGoing = request.endMs < 0
                val endMs = if (isGoing) toMs else Math.min(request.endMs, toMs)
                val isFailed = !isGoing && request.failure != null && FAILURE_CANCELLED != request.failure
                val held = describeHeldBody(request, toMs)

                if (endMs - request.startMs >= MIN_RESPONSE_MS || isFailed && endMs >= request.startMs || held != null) {
                    val detail = describeRequest(request.load, request.networkHistory, request.timings, isGoing,
                        if (isGoing) null else request.failure)
                    result.add(VideoStart.Stage(name, if (held == null) detail else if (detail != null) "$detail, $held" else held, 1,
                        request.startMs, if (held != null) Math.min(request.bodyEndMs, toMs) else endMs))
                }
            }
        }

        /**
         * Of an opening answered at once whose body came slowly and small: the server held its answer back after its headers. E.g. "then
         * 6.8 s for 1 KB". R705SP2G lqzm0iXmk14: a SABR video init took 6.9 s for 1 KB, twice, and no row said where, its headers being under
         * MIN_RESPONSE_MS. Null for one that isn't (a media chunk's body is big, and as slow as the connection).
         */
        private fun describeHeldBody(request: TimedRequest, toMs: Long): String? {
            if (request.endMs < 0 || request.bodyEndMs < 0 || request.bodyEndMs > toMs || request.bodyBytes > HELD_BODY_MAX_BYTES) {
                return null
            }

            val bodyMs = request.bodyEndMs - request.endMs

            if (bodyMs < HELD_BODY_MS) {
                return null
            }

            return String.format(Locale.US, "then %.1f s for %s", bodyMs / 1_000f, VideoStarts.formatBytes(request.bodyBytes))
        }

        /**
         * E.g. "audio init chunk", "audio init chunk, still going", "video chunk, timed out", "video chunk, cancelled", "still going" (its
         * load not known), "audio init chunk, DNS 2 ms, connect 70 ms (TLS 45 ms), h2, response 230 ms" (Cronet's). Null for nothing known.
         *
         * @param networkHistory what its server's media network did before (see MediaNetworks), null for nothing kept
         * @param timings where its time went (see describeTimings), null for not known
         * @param failure why its answer didn't come, e.g. "timed out", null for one that came or waits
         */
        private fun describeRequest(load: String?, networkHistory: String?, timings: String?, isGoing: Boolean,
                                    failure: String?): String? {
            val parts = ArrayList<String>(4)

            if (load != null) {
                parts.add(load)
            }

            if (networkHistory != null) {
                parts.add(networkHistory)
            }

            if (timings != null) {
                parts.add(timings)
            }

            val state = if (isGoing) VideoStarts.DETAIL_GOING else failure

            if (state != null) {
                parts.add(state)
            }

            return if (parts.isEmpty()) null else TextUtils.join(", ", parts)
        }

        /**
         * Which of the player's loads a request is of, e.g. "video init chunk", "audio chunk", "subtitle chunk", "manifest": told by its
         * loader's thread, which it's made on (see Loader#getCurrentLoadable). Null for a request made elsewhere (e.g. on a prefetch's
         * thread) or of another load (e.g. a progressive stream's, whose one request is all of it). Of the requests in flight too (see
         * LoadsInFlight).
         */
        @JvmStatic
        fun describeLoad(loadable: Loader.Loadable?): String? {
            // A side-loaded file (see SingleSampleMediaSource): the app's are the subtitles'
            if (loadable != null && SINGLE_SAMPLE_LOADABLE == loadable.javaClass.name) {
                return LOAD_SUBTITLE
            }

            if (loadable is Chunk) {
                val kind = if (loadable.type == C.DATA_TYPE_MEDIA_INITIALIZATION) LOAD_INIT_CHUNK else LOAD_CHUNK
                val track = trackOf(loadable.trackFormat)

                return if (track != null) "$track $kind" else kind
            }

            return if (loadable is ParsingLoadable<*>) LOAD_MANIFEST else null
        }

        /**
         * "video", "audio", "subtitle", null for one not known (e.g. a muxed stream's)
         */
        private fun trackOf(format: Format?): String? {
            if (format == null) {
                return null
            }

            var trackType = MimeTypes.getTrackType(format.sampleMimeType)

            if (trackType == C.TRACK_TYPE_UNKNOWN) {
                trackType = MimeTypes.getTrackType(format.containerMimeType)
            }

            return when (trackType) {
                C.TRACK_TYPE_VIDEO -> "video"
                C.TRACK_TYPE_AUDIO -> "audio"
                C.TRACK_TYPE_TEXT -> TRACK_SUBTITLE
                else -> null
            }
        }

        /**
         * Also for the error fixer's tests, in another package
         */
        @VisibleForTesting
        @JvmStatic
        @Synchronized
        fun resetForTesting() {
            sPreparedMs = -1
            sConnections.clear()
            sResponses.clear()
            sOpenings.clear()
            sWallClock = VideoStarts.Clock { System.currentTimeMillis() }
        }

        private class OpeningTimer(private val mDataSource: DataSource, private val mIsLookedUpFirst: Boolean) : DataSource {
            /**
             * Of the request open, null for none (e.g. not a network one)
             */
            private var mOpening: TimedRequest? = null

            override fun addTransferListener(transferListener: TransferListener) {
                mDataSource.addTransferListener(transferListener)
            }

            @Throws(IOException::class)
            override fun open(dataSpec: DataSpec): Long {
                // Made on the thread of the load it's of
                // Out of the lock: the first one reads the networks kept (see MediaNetworks)
                val networkHistory = if (isNetwork(dataSpec)) MediaNetworks.describe(dataSpec.uri.host) else null
                val opening = if (isNetwork(dataSpec))
                    addOpening(sClock.now(), -1, describeLoad(CurrentLoad.getCurrentLoadable()), dataSpec.uri.toString(), networkHistory)
                else null
                mOpening = opening
                var failure: IOException? = null
                // What the name was looked up to, when it isn't a public address (see describeAddressKind)
                val addressKind = arrayOfNulls<String>(1)
                val lookupMs = if (opening != null && mIsLookedUpFirst) lookUp(dataSpec.uri, addressKind) else -1L
                val openStartMs = sClock.now()

                if (lookupMs >= 0) {
                    // Of a request before on this thread: this one's is its own
                }

                try {
                    return mDataSource.open(dataSpec)
                } catch (e: IOException) {
                    // E.g. Cronet's connect timed out (S4PGCB6X #4)
                    failure = e
                    throw e
                } finally {
                    if (opening != null) {
                        if (lookupMs >= 0) {
                            val openMs = sClock.now() - openStartMs
                            // Its connect apart from the server's answer (see DefaultHttpDataSource#takeLastConnectMs), when told: DA5VWJ06,
                            // J6KE16NP and PEXG2QKG's slow openings couldn't be put down to the connection or the server
                            val connectMs = -1L // Media3's DefaultHttpDataSource has no connect-timing hook
                            val dns = if (addressKind[0] != null) String.format(Locale.US, "DNS %d ms (%s)", lookupMs, addressKind[0])
                                    else String.format(Locale.US, "DNS %d ms", lookupMs)
                            setOpeningTimings(opening, (if (connectMs >= 0 && connectMs <= openMs)
                                String.format(Locale.US, "%s, connect %d ms, response %d ms", dns, connectMs, openMs - connectMs)
                                else String.format(Locale.US, "%s, connect and response %d ms", dns, openMs)) + describeTimeoutPhase(failure))

                            if (connectMs >= 0) {
                                // A slow path's: the requests after it wait longer for their answers (see AdaptiveReadTimeout)
                                AdaptiveReadTimeout.onConnected(connectMs)
                            }
                        }

                        end(opening, failure)
                    }
                }
            }

            @Throws(IOException::class)
            override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
                val read = mDataSource.read(buffer, offset, readLength)
                val opening = mOpening

                if (opening != null && read > 0) {
                    opening.bodyBytes += read.toLong()
                }

                return read
            }

            override fun getUri(): Uri? {
                return mDataSource.uri
            }

            override fun getResponseHeaders(): Map<String, List<String>> {
                return mDataSource.responseHeaders
            }

            @Throws(IOException::class)
            override fun close() {
                val opening = mOpening
                mOpening = null

                try {
                    mDataSource.close()
                } finally {
                    if (opening != null) {
                        endBody(opening)
                    }
                }
            }

            /**
             * How long the name's lookup took, -1 for none made: no host, or a request through a proxy, which looks the name up itself (a
             * network whose own lookups fail or hang, the proxy's reason, would wait for one before every request). One that fails is the
             * request's to fail on its own.
             */
            private fun lookUp(uri: Uri, addressKind: Array<String?>): Long {
                val host = uri.host

                if (host == null || isProxied(uri)) {
                    return -1L
                }

                val startMs = sClock.now()

                try {
                    val addresses = InetAddress.getAllByName(host)
                    addressKind[0] = if (addresses.size > 0) describeAddressKind(addresses[0]) else null
                } catch (e: UnknownHostException) {
                    // The request fails on its own
                } catch (e: SecurityException) {
                    // The request fails on its own
                }

                return sClock.now() - startMs
            }

            /**
             * Of the default engine's opening that timed out, where (see AdaptiveReadTimeout#getTimeoutPhase), e.g. ", timed out in its TLS
             * handshake": its rows said "connect and response 12083 ms" (YBVDMEDF #1-#2, 9SPH83NE), a connect that didn't answer and a
             * server that held its answer alike. Empty for none.
             */
            private fun describeTimeoutPhase(failure: IOException?): String {
                if (failure == null || "timed out" != describeFailure(failure)) {
                    return ""
                }

                val phase = AdaptiveReadTimeout.getTimeoutPhase(failure)

                return if (phase != null) ", timed out in its $phase" else ", timed out waiting for its answer"
            }

            /**
             * The request goes through a proxy (e.g. the system's): true when it can't be told
             */
            private fun isProxied(uri: Uri): Boolean {
                try {
                    val selector = ProxySelector.getDefault() ?: return false

                    for (proxy in selector.select(URI(uri.toString()))) {
                        if (proxy.type() != Proxy.Type.DIRECT) {
                            return true
                        }
                    }

                    return false
                } catch (e: URISyntaxException) {
                    return true
                } catch (e: RuntimeException) {
                    return true
                }
            }

            /**
             * A file or an asset isn't a request
             */
            private fun isNetwork(dataSpec: DataSpec): Boolean {
                val scheme = dataSpec.uri.scheme

                return "http".equals(scheme, ignoreCase = true) || "https".equals(scheme, ignoreCase = true)
            }
        }
    }
}
