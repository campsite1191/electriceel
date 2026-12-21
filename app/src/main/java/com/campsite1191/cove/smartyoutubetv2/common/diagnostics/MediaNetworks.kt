package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context
import android.content.SharedPreferences
import android.text.TextUtils

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.smartyoutubetv2.sabr.GoogleVideoHosts
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream

import java.util.ArrayList
import java.util.Collections
import java.util.HashMap
import java.util.LinkedHashMap

/**
 * When each media network (the sn-... part of a googlevideo server's name, see GoogleVideoHosts#getNetwork) last failed to answer, or
 * sent a SABR request elsewhere (a redirect), kept across runs. Told on a start's connect and opening rows (see Connections), e.g.
 * "network failed 6 min ago", "network redirected 40 s ago": 7FK3424J, 3MQRCX39 and FE3H8Z7Z had 4 s hangs of an init chunk on a video's
 * first server, some in a new process, and eleven redirects from it, and nothing told whether it was the same network each time. The
 * failures are also given back to GoogleVideoHosts by a new process, which skipped none of them before (see GoogleVideoHosts.Store).
 * The names are kept on the device only: a row tells how long ago, not which network.
 */
class MediaNetworks private constructor() {
    companion object {
        private const val PREFS = "media_networks"
        private const val KEY_FAILED = "failed:"
        private const val KEY_REDIRECTED = "redirected:"

        /**
         * The networks kept of each, the ones told longest ago dropped past it
         */
        @VisibleForTesting
        internal const val MAX_NETWORKS = 32

        @VisibleForTesting
        @JvmField
        internal var sClock: HostRecency.Clock = HostRecency.Clock { System.currentTimeMillis() }

        private var sContext: Context? = null
        private var sPrefs: SharedPreferences? = null

        /**
         * By network, when it last failed or redirected (wall clock), the longest ago first
         */
        private val sFailed = LinkedHashMap<String, Long>()
        private val sRedirected = LinkedHashMap<String, Long>()

        /**
         * Kept by the runs before, read at the first use (on its thread). Till it's called, nothing is kept or told.
         */
        @JvmStatic
        fun init(context: Context?) {
            synchronized(this) {
                if (context != null) {
                    sContext = context.applicationContext ?: context
                }
            }

            GoogleVideoHosts.setStore(object : GoogleVideoHosts.Store {
                override fun onNetworkFailed(network: String) {
                    onFailed(network)
                }

                override val failedAgoMs: Map<String, Long>
                    get() = getFailedAgoMs()
            })
            SabrStream.setRedirectListener { fromUrl, _ -> onRedirected(fromUrl) }
        }

        /**
         * The network failed to answer now (see GoogleVideoHosts#markNetworkFailed)
         */
        @VisibleForTesting
        @JvmStatic
        @Synchronized
        internal fun onFailed(network: String?) {
            put(sFailed, KEY_FAILED, network)
        }

        /**
         * A SABR request to the URL was sent elsewhere now: its network's (see SabrStream.RedirectListener)
         */
        @VisibleForTesting
        @JvmStatic
        @Synchronized
        internal fun onRedirected(fromUrl: String?) {
            put(sRedirected, KEY_REDIRECTED, GoogleVideoHosts.getNetwork(GoogleVideoHosts.getHost(fromUrl)))
        }

        /**
         * Of the host's network, what it did before, e.g. "network failed 6 min ago", "network redirected 40 s ago", "network failed 2 h
         * ago, redirected 6 min ago". Null for one with nothing kept, another server than a googlevideo one, or none known (see #init).
         */
        @JvmStatic
        @Synchronized
        fun describe(host: String?): String? {
            load()
            val network = GoogleVideoHosts.getNetwork(host)

            if (sPrefs == null || network == null) {
                return null
            }

            val now = sClock.now()
            val failedMs = sFailed[network]
            val redirectedMs = sRedirected[network]
            val parts = ArrayList<String>(2)

            if (failedMs != null) {
                parts.add("failed " + HostRecency.describeAgo(Math.max(0L, now - failedMs)) + " ago")
            }

            if (redirectedMs != null) {
                parts.add("redirected " + HostRecency.describeAgo(Math.max(0L, now - redirectedMs)) + " ago")
            }

            return if (parts.isEmpty()) null else "network " + TextUtils.join(", ", parts)
        }

        /**
         * Each network that failed, with how long ago (see GoogleVideoHosts.Store#getFailedAgoMs)
         */
        @Synchronized
        private fun getFailedAgoMs(): Map<String, Long> {
            load()
            val result = HashMap<String, Long>()
            val now = sClock.now()

            for ((key, value) in sFailed) {
                result[key] = Math.max(0L, now - value)
            }

            return result
        }

        /**
         * Under the class's lock
         */
        private fun put(networks: LinkedHashMap<String, Long>, keyPrefix: String, network: String?) {
            load()
            val prefs = sPrefs

            if (prefs == null || network == null) {
                return
            }

            val now = sClock.now()
            networks.remove(network)
            networks[network] = now
            val editor = prefs.edit().putLong(keyPrefix + network, now)
            val oldest = networks.keys.iterator()

            while (networks.size > MAX_NETWORKS && oldest.hasNext()) {
                editor.remove(keyPrefix + oldest.next())
                oldest.remove()
            }

            editor.apply()
        }

        /**
         * Under the class's lock
         */
        private fun load() {
            val context = sContext

            if (sPrefs != null || context == null) {
                return
            }

            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            sPrefs = prefs
            val entries: MutableList<Map.Entry<String, *>> = ArrayList(prefs.all.entries)
            Collections.sort(entries) { a, b -> toLong(a.value).compareTo(toLong(b.value)) }
            sFailed.clear()
            sRedirected.clear()

            for (entry in entries) {
                val key = entry.key

                if (key.startsWith(KEY_FAILED)) {
                    sFailed[key.substring(KEY_FAILED.length)] = toLong(entry.value)
                } else if (key.startsWith(KEY_REDIRECTED)) {
                    sRedirected[key.substring(KEY_REDIRECTED.length)] = toLong(entry.value)
                }
            }
        }

        private fun toLong(value: Any?): Long {
            return if (value is Long) value else 0L
        }

        /**
         * The state of a test, or of a run before it
         */
        @VisibleForTesting
        internal fun resetForTesting() {
            // Out of the class's lock: GoogleVideoHosts asks the store under its own
            GoogleVideoHosts.setStore(null)
            SabrStream.setRedirectListener(null)

            synchronized(this) {
                val prefs = sPrefs

                if (prefs != null) {
                    prefs.edit().clear().apply()
                }

                sPrefs = null
                sContext = null
                sFailed.clear()
                sRedirected.clear()
                sClock = HostRecency.Clock { System.currentTimeMillis() }
            }
        }
    }
}
