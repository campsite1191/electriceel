package com.campsite1191.cove.media.sabr

import androidx.annotation.VisibleForTesting
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The other hosts a signed googlevideo URL can be asked on, as the YouTube app builds them (21.44), and the media networks that
 * failed lately. Both the SABR and the DASH requests use them. No Android dependency: plain JUnit tests.
 */
internal object GoogleVideoHosts {
    private const val GOOGLEVIDEO_SUFFIX = ".googlevideo.com"
    private const val A1_SUFFIX = ".a1" + GOOGLEVIDEO_SUFFIX

    @VisibleForTesting
    val REDIRECTOR_HOST = "redirector" + GOOGLEVIDEO_SUFFIX

    private const val VIDEOPLAYBACK_PATH = "/videoplayback"

    /**
     * How long a media network that failed to answer stays skipped. Restarting the engine or reloading the video builds new
     * requests from the same player response, which would otherwise go to the broken network again (e.g. an ISP-hosted cache node
     * that hangs on cache misses).
     */
    private const val FAILED_NETWORK_TTL_MS = 30 * 60 * 1_000L
    private val failedNetworks = HashMap<String, Long>()
    private val failedNetworksLock = ReentrantLock()

    /**
     * Keeps the networks marked failed across runs (see #setStore), null for none. Under sFailedNetworks' lock.
     */
    private var networkStateStore: Store? = null

    /**
     * The store's networks were given back to sFailedNetworks. Under its lock.
     */
    private var isRestored = false

    /**
     * Keeps the networks marked failed across runs. A new process skipped none of them: its first requests went to the network that had
     * just hung (7FK3424J, 3MQRCX39: three of five 4 s hangs of an init chunk on a video's first server were a new process's first
     * video).
     */
    interface Store {
        /**
         * The network was marked failed now
         */
        fun onNetworkFailed(network: String)

        /**
         * The networks marked failed by the runs before (and this one), with how long ago each was. Asked once, at the first mark or
         * check, on its thread.
         */
        val failedAgoMs: Map<String, Long>
    }

    /**
     * The URL on the fallback host the YouTube app switches to: `r{fvip}---{mn[1]}.googlevideo.com`, with
     * `fallback_count=1`. Null when the URL doesn't name one (no fvip or a single network) or is already on it.
     */
    fun toFallbackUrl(url: String?): String? {
        val uri = url?.toHttpUrlOrNull() ?: return null
        val host = uri.host

        if (!host.endsWith(GOOGLEVIDEO_SUFFIX)) {
            return null
        }

        val fvip = uri.queryParameter("fvip")
        val networks = uri.queryParameter("mn")

        if (!isHostLabel(fvip) || networks == null) {
            return null
        }

        val network = networks.split(",").toTypedArray()

        if (network.size < 2 || !isHostLabel(network[1])) {
            return null
        }

        val fallbackHost = "r$fvip---${network[1]}$GOOGLEVIDEO_SUFFIX"

        if (fallbackHost.equals(host, ignoreCase = true)) {
            return null
        }

        return uri.newBuilder()
            .host(fallbackHost)
            .addQueryParameter("fallback_count", "1")
            .build()
            .toString()
    }

    /**
     * The URL on the redirector, which answers with a redirect to a host that works: the YouTube app's last resort. Only for a GET:
     * OkHttp follows a 302 to a POST with a GET, without its body. Null when the URL isn't a media one with its parameters in the
     * query (e.g. a manifest, or a live segment's path-style URL), or is on the redirector already.
     */
    fun toRedirectorUrl(url: String?): String? {
        val uri = url?.toHttpUrlOrNull() ?: return null
        val host = uri.host

        if (uri.username.isNotEmpty() || uri.password.isNotEmpty()) {
            return null
        }

        if (extractNetwork(host) == null || uri.encodedPath != VIDEOPLAYBACK_PATH) {
            return null
        }

        var builder = uri.newBuilder()
            .host(REDIRECTOR_HOST)
            .addQueryParameter("cmo", "pf=1")

        if (host.endsWith(A1_SUFFIX)) {
            builder = builder.addQueryParameter("cmo", "td=a1.googlevideo.com")
        }

        return builder.build().toString()
    }

    /**
     * Whether two URLs ask for the same media on the same host: host, path and signatures as the YouTube app compares them. Other
     * parameters (e.g. the request number or the segment) don't count.
     */
    fun isSameMedia(url: String?, other: String?): Boolean {
        val uri = url?.toHttpUrlOrNull() ?: return false
        val otherUri = other?.toHttpUrlOrNull() ?: return false

        return uri.host.equals(otherUri.host, ignoreCase = true) &&
            uri.encodedPath == otherUri.encodedPath &&
            uri.queryParameter("signature") == otherUri.queryParameter("signature") &&
            uri.queryParameter("sig") == otherUri.queryParameter("sig") &&
            uri.queryParameter("lsig") == otherUri.queryParameter("lsig")
    }

    fun getHost(url: String?): String? = url?.toHttpUrlOrNull()?.host

    /**
     * Skips the media network of this URL's host for a while (see FAILED_NETWORK_TTL_MS)
     */
    fun markNetworkFailed(url: String?) {
        val network = extractNetwork(getHost(url))

        if (network == null) {
            return
        }

        val store: Store?

        (failedNetworksLock).withLock {
            restoreIfNeeded()
            failedNetworks[network] = nowMs() + FAILED_NETWORK_TTL_MS
            store = networkStateStore
        }

        if (store != null) {
            store.onNetworkFailed(network)
        }
    }

    /**
     * Keeps the networks marked failed across runs, and gives back the ones still within FAILED_NETWORK_TTL_MS at the first mark or
     * check. Null for none.
     */
    fun updateStore(store: Store?) {
        (failedNetworksLock).withLock {
            networkStateStore = store
            isRestored = false
        }
    }

    /**
     * Under sFailedNetworks' lock
     */
    private fun restoreIfNeeded() {
        val store = networkStateStore

        if (isRestored || store == null) {
            return
        }

        isRestored = true
        val now = nowMs()

        for (failed in store.failedAgoMs.entries) {
            val agoMs = failed.value
            val leftMs = if (agoMs != null) FAILED_NETWORK_TTL_MS - agoMs else -1

            if (leftMs > 0 && !failedNetworks.containsKey(failed.key)) {
                failedNetworks[failed.key] = now + leftMs
            }
        }
    }

    /**
     * The media network of the host, e.g. sn-4gxb5u-qo3l of rr1---sn-4gxb5u-qo3l.googlevideo.com; null for another host
     */
    fun getNetwork(host: String?): String? = extractNetwork(host)

    fun isNetworkFailed(url: String?): Boolean {
        val network = extractNetwork(getHost(url))

        if (network == null) {
            return false
        }

        (failedNetworksLock).withLock {
            restoreIfNeeded()
            val expiresAt = failedNetworks[network]

            if (expiresAt == null) {
                return false
            }

            if (expiresAt <= nowMs()) {
                failedNetworks.remove(network)
                return false
            }

            return true
        }
    }

    /**
     * Not skipped anymore: e.g. every host of a URL failed, and the first is tried again (see SabrCdnSelector)
     */
    fun clearNetworkFailed(url: String?) {
        val network = extractNetwork(getHost(url))

        if (network == null) {
            return
        }

        (failedNetworksLock).withLock {
            restoreIfNeeded()
            failedNetworks.remove(network)
        }
    }

    @VisibleForTesting
    fun clearFailedNetworks() {
        (failedNetworksLock).withLock {
            failedNetworks.clear()
            networkStateStore = null
            isRestored = false
        }
    }

    private fun nowMs(): Long {
        return System.nanoTime() / 1_000_000 // monotonic, no Android dependency
    }

    /**
     * The media network of a host: sn-4gxb5u-qo3l of rr1---sn-4gxb5u-qo3l.googlevideo.com
     */
    private fun extractNetwork(host: String?): String? {
        if (host == null || !host.endsWith(GOOGLEVIDEO_SUFFIX)) {
            return null
        }

        val networkStart = host.indexOf("---")
        val networkEnd = host.length - GOOGLEVIDEO_SUFFIX.length

        if (networkStart < 0 || networkStart + 3 >= networkEnd) {
            return null
        }

        return host.substring(networkStart + 3, networkEnd).lowercase()
    }

    private fun isHostLabel(value: String?): Boolean = value != null && value.matches(Regex("[A-Za-z0-9-]+"))
}
