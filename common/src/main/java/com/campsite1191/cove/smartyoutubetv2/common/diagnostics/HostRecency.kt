package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context
import android.content.SharedPreferences

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import java.util.ArrayList
import java.util.LinkedHashMap
import java.util.Locale

/**
 * When the device last looked up each server's name, kept across runs: a slow lookup of a name looked up an hour before and one of a
 * name never seen ask for different fixes (looking up the names seen lately ahead, or nothing to do). ZEWM787N and 671PQG5E: an open's
 * first lookup took 0.7-2.75 s, N52TDY3Z's 0.6-0.9 s, and nothing told whether the name had been looked up before. Kept by a hash of
 * the name, not the name; told as "host new" or "host seen 2 h ago" on a slow lookup's row (see Connections).
 */
object HostRecency {
    private const val PREFS = "host_recency"

    /**
     * The names kept, the ones looked up longest ago dropped past it
     */
    @VisibleForTesting
    internal const val MAX_HOSTS = 64

    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 60 * MINUTE_MS
    private const val DAY_MS = 24 * HOUR_MS

    @VisibleForTesting
    @JvmField
    internal var sClock: Clock = Clock { System.currentTimeMillis() }

    /**
     * Of the app, kept by #init: the names kept are read at the first lookup, off the main thread
     */
    @Nullable
    private var sContext: Context? = null

    @Nullable
    private var sPrefs: SharedPreferences? = null

    /**
     * By the name's key, when it was last looked up (wall clock), the longest ago first
     */
    private val sSeen = LinkedHashMap<String, Long>()

    /**
     * Of MediaNetworks too
     */
    fun interface Clock {
        fun now(): Long
    }

    /**
     * The names kept by the runs before, read at the first lookup (on its thread). Till it's called, none is told.
     */
    @JvmStatic
    @Synchronized
    fun init(context: Context?) {
        if (context != null) {
            sContext = context.applicationContext ?: context
        }
    }

    private fun load() {
        val context = sContext

        if (sPrefs != null || context == null) {
            return
        }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sPrefs = prefs
        val entries = ArrayList(prefs.all.entries)
        entries.sortWith(Comparator { a, b -> toLong(a.value).compareTo(toLong(b.value)) })
        sSeen.clear()

        for (entry in entries) {
            sSeen[entry.key] = toLong(entry.value)
        }
    }

    /**
     * The name was looked up now: when before, e.g. "host new", "host seen 2 h ago". Null when not known (see #init) or with no name.
     */
    @Nullable
    @JvmStatic
    @Synchronized
    fun onLookup(@Nullable host: String?): String? {
        load()
        val prefs = sPrefs

        if (prefs == null || host == null || host.isEmpty()) {
            return null
        }

        val key = keyOf(host)
        val now = sClock.now()
        val before = sSeen.remove(key)
        sSeen[key] = now
        val editor = prefs.edit().putLong(key, now)
        val oldest = sSeen.keys.iterator()

        while (sSeen.size > MAX_HOSTS && oldest.hasNext()) {
            editor.remove(oldest.next())
            oldest.remove()
        }

        editor.apply()

        return if (before == null) "host new" else "host seen " + describeAgo(Math.max(0L, now - before)) + " ago"
    }

    /**
     * E.g. "40 s", "12 min", "2 h", "3 d" (see MediaNetworks too)
     */
    @JvmStatic
    fun describeAgo(ms: Long): String {
        if (ms < MINUTE_MS) {
            return "${ms / 1_000} s"
        }

        if (ms < HOUR_MS) {
            return "${ms / MINUTE_MS} min"
        }

        if (ms < 2 * DAY_MS) {
            return "${ms / HOUR_MS} h"
        }

        return String.format(Locale.US, "%d d", ms / DAY_MS)
    }

    private fun keyOf(host: String): String {
        return Integer.toHexString(host.lowercase(Locale.US).hashCode())
    }

    private fun toLong(value: Any?): Long {
        return if (value is Long) value else 0L
    }

    /**
     * The state of a test, or of a run before it
     */
    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting() {
        sPrefs?.edit()?.clear()?.apply()

        sPrefs = null
        sContext = null
        sSeen.clear()
        sClock = Clock { System.currentTimeMillis() }
    }
}
