package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting

/**
 * The last lowering for the line's speed (see ErrorFixerController#applyLineCap): the limit it set, when, how long it holds, and the
 * network it was measured on. Kept across runs: a process that ended took it along, and the next one started 4K on the same slow line
 * again. B9RHP23Z #1 lowered a 4K25 to 1440p on a 5.5 Mbps line at 11:38; the process ended, and HAHBEMM7 #1 at 12:00 started a 4K60
 * on 4.0 Mbps, a 15.1 s start. Only on the network it was measured on (e.g. not on the Ethernet after a slow Wi-Fi's).
 */
object LineCaps {
    private const val PREFS = "line_cap"
    private const val KEY_LIMIT = "limit"
    private const val KEY_TIME = "time"
    private const val KEY_KEEP_MS = "keep_ms"
    private const val KEY_NETWORK = "network"

    @JvmField
    @VisibleForTesting
    var clock: Clock = Clock { System.currentTimeMillis() }

    /**
     * @param limit as ExoFormatItem#fromVideoSpec reads it
     * @param keepMs how long it holds from now
     * @param network the transport it was measured on (see DeviceCapabilities#getNetworkTransport)
     */
    @JvmStatic
    @Synchronized
    fun remember(context: Context?, limit: String?, keepMs: Long, network: String?) {
        if (context == null || limit == null || keepMs <= 0) {
            return
        }

        getPrefs(context).edit()
            .putString(KEY_LIMIT, limit)
            .putLong(KEY_TIME, clock.now())
            .putLong(KEY_KEEP_MS, keepMs)
            .putString(KEY_NETWORK, network)
            .apply()
    }

    /**
     * The one kept, while it holds, measured on the network given: null for none
     */
    @JvmStatic
    @Synchronized
    fun get(context: Context?, network: String?): Cap? {
        if (context == null) {
            return null
        }

        val prefs = getPrefs(context)
        val limit = prefs.getString(KEY_LIMIT, null)
        val keepMs = prefs.getLong(KEY_KEEP_MS, 0)
        val leftMs = prefs.getLong(KEY_TIME, 0) + keepMs - clock.now()

        // A clock set back since (e.g. by the network's time) gives more than it was kept for: not trusted
        if (limit == null || leftMs <= 0 || leftMs > keepMs || !isSame(network, prefs.getString(KEY_NETWORK, null))) {
            return null
        }

        return Cap(limit, leftMs, keepMs)
    }

    @JvmStatic
    @Synchronized
    fun forget(context: Context?) {
        if (context != null) {
            getPrefs(context).edit().clear().apply()
        }
    }

    private fun isSame(network: String?, kept: String?): Boolean =
        if (network != null) network == kept else kept == null

    private fun getPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @JvmStatic
    @VisibleForTesting
    @Synchronized
    fun resetForTesting(context: Context) {
        getPrefs(context).edit().clear().commit()
    }

    /**
     * A cap kept: its limit and how long it's held still
     */
    class Cap(
        /**
         * As ExoFormatItem#fromVideoSpec reads it, e.g. "2560,1440,60,vp9"
         */
        @JvmField val limit: String,
        @JvmField val leftMs: Long,
        @JvmField val keepMs: Long
    )

    fun interface Clock {
        fun now(): Long
    }
}
