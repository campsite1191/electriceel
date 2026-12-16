package com.liskovsoft.smartyoutubetv2.sabr

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import java.io.UnsupportedEncodingException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.HashMap

/**
 * The other hosts a signed googlevideo URL can be asked on, as the YouTube app builds them (21.44), and the media networks that
 * failed lately. Both the SABR and the DASH requests use them. No Android dependency: plain JUnit tests.
 */
object GoogleVideoHosts {
    private const val GOOGLEVIDEO_SUFFIX = ".googlevideo.com"
    private const val A1_SUFFIX = ".a1" + GOOGLEVIDEO_SUFFIX

    @VisibleForTesting
    @JvmField
    val REDIRECTOR_HOST = "redirector" + GOOGLEVIDEO_SUFFIX

    private const val VIDEOPLAYBACK_PATH = "/videoplayback"

    /**
     * How long a media network that failed to answer stays skipped. Restarting the engine or reloading the video builds new
     * requests from the same player response, which would otherwise go to the broken network again (e.g. an ISP-hosted cache node
     * that hangs on cache misses).
     */
    private const val FAILED_NETWORK_TTL_MS = 30 * 60 * 1_000L
    private val sFailedNetworks = HashMap<String, Long>()

    /**
     * Keeps the networks marked failed across runs (see #setStore), null for none. Under sFailedNetworks' lock.
     */
    @Nullable
    private var sStore: Store? = null

    /**
     * The store's networks were given back to sFailedNetworks. Under its lock.
     */
    private var sIsRestored = false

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
    @JvmStatic
    @Nullable
    fun toFallbackUrl(@Nullable url: String?): String? {
        val uri = parse(url)
        val host = uri?.host

        if (host == null || !host.endsWith(GOOGLEVIDEO_SUFFIX)) {
            return null
        }

        val fvip = getQueryParameter(uri.rawQuery, "fvip")
        val networks = getQueryParameter(uri.rawQuery, "mn")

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

        val result = replaceHost(url!!, uri, fallbackHost)

        return if (result != null) appendQueryParameter(result, "fallback_count", "1") else null
    }

    /**
     * The URL on the redirector, which answers with a redirect to a host that works: the YouTube app's last resort. Only for a GET:
     * OkHttp follows a 302 to a POST with a GET, without its body. Null when the URL isn't a media one with its parameters in the
     * query (e.g. a manifest, or a live segment's path-style URL), or is on the redirector already.
     */
    @JvmStatic
    @Nullable
    fun toRedirectorUrl(@Nullable url: String?): String? {
        val uri = parse(url)
        val host = uri?.host

        if (extractNetwork(host) == null || uri?.rawPath != VIDEOPLAYBACK_PATH) {
            return null
        }

        var result = replaceHost(url!!, uri, REDIRECTOR_HOST)

        if (result == null) {
            return null
        }

        result = appendQueryParameter(result, "cmo", "pf=1")

        return if (host!!.endsWith(A1_SUFFIX)) appendQueryParameter(result, "cmo", "td=a1.googlevideo.com") else result
    }

    /**
     * Whether two URLs ask for the same media on the same host: host, path and signatures as the YouTube app compares them. Other
     * parameters (e.g. the request number or the segment) don't count.
     */
    @JvmStatic
    fun isSameMedia(@Nullable url: String?, @Nullable other: String?): Boolean {
        val uri = parse(url)
        val otherUri = parse(other)

        if (uri == null || otherUri == null) {
            return false
        }

        return equalsIgnoreCase(uri.host, otherUri.host) &&
                equals(uri.rawPath, otherUri.rawPath) &&
                equals(getQueryParameter(uri.rawQuery, "signature"), getQueryParameter(otherUri.rawQuery, "signature")) &&
                equals(getQueryParameter(uri.rawQuery, "sig"), getQueryParameter(otherUri.rawQuery, "sig")) &&
                equals(getQueryParameter(uri.rawQuery, "lsig"), getQueryParameter(otherUri.rawQuery, "lsig"))
    }

    @JvmStatic
    @Nullable
    fun getHost(@Nullable url: String?): String? {
        val uri = parse(url)

        return uri?.host
    }

    /**
     * Skips the media network of this URL's host for a while (see FAILED_NETWORK_TTL_MS)
     */
    @JvmStatic
    fun markNetworkFailed(@Nullable url: String?) {
        val network = extractNetwork(getHost(url))

        if (network == null) {
            return
        }

        val store: Store?

        synchronized(sFailedNetworks) {
            restoreIfNeeded()
            sFailedNetworks[network] = nowMs() + FAILED_NETWORK_TTL_MS
            store = sStore
        }

        if (store != null) {
            store.onNetworkFailed(network)
        }
    }

    /**
     * Keeps the networks marked failed across runs, and gives back the ones still within FAILED_NETWORK_TTL_MS at the first mark or
     * check. Null for none.
     */
    @JvmStatic
    fun setStore(@Nullable store: Store?) {
        synchronized(sFailedNetworks) {
            sStore = store
            sIsRestored = false
        }
    }

    /**
     * Under sFailedNetworks' lock
     */
    private fun restoreIfNeeded() {
        val store = sStore

        if (sIsRestored || store == null) {
            return
        }

        sIsRestored = true
        val now = nowMs()

        for (failed in store.failedAgoMs.entries) {
            val agoMs = failed.value
            val leftMs = if (agoMs != null) FAILED_NETWORK_TTL_MS - agoMs else -1

            if (leftMs > 0 && !sFailedNetworks.containsKey(failed.key)) {
                sFailedNetworks[failed.key] = now + leftMs
            }
        }
    }

    /**
     * The media network of the host, e.g. sn-4gxb5u-qo3l of rr1---sn-4gxb5u-qo3l.googlevideo.com; null for another host
     */
    @JvmStatic
    @Nullable
    fun getNetwork(@Nullable host: String?): String? {
        return extractNetwork(host)
    }

    @JvmStatic
    fun isNetworkFailed(@Nullable url: String?): Boolean {
        val network = extractNetwork(getHost(url))

        if (network == null) {
            return false
        }

        synchronized(sFailedNetworks) {
            restoreIfNeeded()
            val expiresAt = sFailedNetworks[network]

            if (expiresAt == null) {
                return false
            }

            if (expiresAt <= nowMs()) {
                sFailedNetworks.remove(network)
                return false
            }

            return true
        }
    }

    /**
     * Not skipped anymore: e.g. every host of a URL failed, and the first is tried again (see SabrCdnSelector)
     */
    @JvmStatic
    fun clearNetworkFailed(@Nullable url: String?) {
        val network = extractNetwork(getHost(url))

        if (network == null) {
            return
        }

        synchronized(sFailedNetworks) {
            restoreIfNeeded()
            sFailedNetworks.remove(network)
        }
    }

    @VisibleForTesting
    @JvmStatic
    fun clearFailedNetworks() {
        synchronized(sFailedNetworks) {
            sFailedNetworks.clear()
            sStore = null
            sIsRestored = false
        }
    }

    private fun nowMs(): Long {
        return System.nanoTime() / 1_000_000 // monotonic, no Android dependency
    }

    /**
     * The media network of a host: sn-4gxb5u-qo3l of rr1---sn-4gxb5u-qo3l.googlevideo.com
     */
    @Nullable
    private fun extractNetwork(@Nullable host: String?): String? {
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

    private fun isHostLabel(@Nullable value: String?): Boolean {
        return value != null && value.matches(Regex("[A-Za-z0-9-]+"))
    }

    @Nullable
    private fun parse(@Nullable url: String?): URI? {
        if (url == null) {
            return null
        }

        try {
            return URI.create(url)
        } catch (e: IllegalArgumentException) {
            return null
        }
    }

    @Nullable
    private fun getQueryParameter(@Nullable rawQuery: String?, key: String): String? {
        if (rawQuery == null) {
            return null
        }

        for (pair in rawQuery.split("&").toTypedArray()) {
            val separator = pair.indexOf('=')
            val rawKey = if (separator >= 0) pair.substring(0, separator) else pair

            if (key == decode(rawKey)) {
                return decode(if (separator >= 0) pair.substring(separator + 1) else "")
            }
        }

        return null
    }

    private fun appendQueryParameter(url: String, key: String, value: String): String {
        val fragmentStart = url.indexOf('#')
        val base = if (fragmentStart >= 0) url.substring(0, fragmentStart) else url
        val fragment = if (fragmentStart >= 0) url.substring(fragmentStart) else ""
        val separator = if (base.indexOf('?') < 0) "?" else if (base.endsWith("?") || base.endsWith("&")) "" else "&"

        return base + separator + encode(key) + "=" + encode(value) + fragment
    }

    private fun decode(value: String): String {
        try {
            return URLDecoder.decode(value, "UTF-8")
        } catch (e: UnsupportedEncodingException) {
            return value
        } catch (e: IllegalArgumentException) {
            return value
        }
    }

    private fun encode(value: String): String {
        try {
            return URLEncoder.encode(value, "UTF-8")
        } catch (e: UnsupportedEncodingException) {
            throw IllegalStateException(e)
        }
    }

    @Nullable
    private fun replaceHost(url: String, uri: URI, host: String): String? {
        val oldAuthority = uri.rawAuthority

        if (oldAuthority == null || uri.rawUserInfo != null) {
            return null
        }

        val newAuthority = if (uri.port >= 0) "$host:${uri.port}" else host
        var authorityStart = url.indexOf("//$oldAuthority")

        if (authorityStart < 0) {
            return null
        }

        authorityStart += 2

        return url.substring(0, authorityStart) + newAuthority + url.substring(authorityStart + oldAuthority.length)
    }

    private fun equals(@Nullable a: String?, @Nullable b: String?): Boolean {
        return if (a == null) b == null else a == b
    }

    private fun equalsIgnoreCase(@Nullable a: String?, @Nullable b: String?): Boolean {
        return if (a == null) b == null else a.equals(b, ignoreCase = true)
    }
}
