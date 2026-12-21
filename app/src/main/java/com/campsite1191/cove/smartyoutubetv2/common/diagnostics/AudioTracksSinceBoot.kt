package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings

import androidx.annotation.VisibleForTesting

import org.json.JSONException
import org.json.JSONObject

/**
 * The AudioTracks the app's players built, and the ones the device refused, since the device booted, every process of the app's
 * counted. A Shield refused every track about 1.5 days after each restart till the next one (FARAJV5R #16, #101; RHV02ZE3): after
 * about as many tracks each time, the app's own churn fills the device (each seek builds a new one); after about as long, it's the
 * time. And when the last one opened, with how long the device slept since: the failures are seen, not when they began.
 */
object AudioTracksSinceBoot {
    @VisibleForTesting
    internal const val PREFS = "diagnostics_audio_tracks_since_boot"
    private const val KEY_BOOT_COUNT = "bootCount"
    private const val KEY_BOOT_WALL_MS = "bootWallMs"
    private const val KEY_SINCE_MS = "sinceMs"
    private const val KEY_SAVED_MS = "savedMs"
    private const val KEY_BUILT = "built"
    private const val KEY_REFUSED = "refused"
    private const val KEY_FAILED = "failed"
    private const val KEY_LAST_BUILT_MS = "lastBuiltMs"
    private const val KEY_LAST_BUILT_SLEPT_MS = "lastBuiltSleptMs"
    private const val KEY_FIRST_FAILED_MS = "firstFailedMs"
    private const val KEY_BUILT_BEFORE_FIRST_FAILED = "builtBeforeFirstFailed"

    /**
     * Without a boot count (the setting unreadable): the same boot if it booted this close to the time saved, the clock's corrections
     * allowed
     */
    private const val BOOT_WALL_TOLERANCE_MS = 60_000L

    private var sPrefs: SharedPreferences? = null
    private var sBootCount = -1
    private var sBootWallMs = 0L

    /**
     * Since the device booted (elapsed realtime) the counting began: the app's first process of the boot that counted
     */
    private var sSinceMs = 0L
    private var sBuilt = 0L
    private var sRefused = 0L
    private var sFailed = 0L

    /**
     * When the last one opened (elapsed realtime), and how long the device had slept since it booted by then, -1 for none
     */
    private var sLastBuiltMs = -1L
    private var sLastBuiltSleptMs = -1L

    /**
     * When the first was refused past the retries this boot (elapsed realtime), and the ones built before it, -1 for none
     */
    private var sFirstFailedMs = -1L
    private var sBuiltBeforeFirstFailed = -1L

    @VisibleForTesting
    @JvmField
    internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    /**
     * Doesn't run while the device sleeps: elapsed realtime minus this is the sleep since the device booted
     */
    @VisibleForTesting
    @JvmField
    internal var sUptime: VideoStarts.Clock = VideoStarts.Clock { SystemClock.uptimeMillis() }

    @VisibleForTesting
    @JvmField
    internal var sWallClock: VideoStarts.Clock = VideoStarts.Clock { System.currentTimeMillis() }

    private val LISTENER: AudioTrackCounts.Listener = object : AudioTrackCounts.Listener {
        override fun onBuilt() {
            AudioTracksSinceBoot.onBuilt()
        }

        override fun onRefused() {
            AudioTracksSinceBoot.onRefused()
        }

        override fun onFailed() {
            AudioTracksSinceBoot.onFailed()
        }
    }

    /**
     * When the process starts (see MainApplication): the counts so far this boot are read, another boot's dropped, and the players'
     * tracks counted from now on
     */
    @JvmStatic
    @Synchronized
    fun init(context: Context?) {
        if (sPrefs != null || context == null) {
            return
        }

        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val bootCount = readBootCount(appContext.contentResolver)
        val nowMs = sClock.now()
        val bootWallMs = sWallClock.now() - nowMs

        if (isSameBoot(prefs, bootCount, bootWallMs, nowMs)) {
            sBootCount = prefs.getInt(KEY_BOOT_COUNT, -1)
            sBootWallMs = prefs.getLong(KEY_BOOT_WALL_MS, bootWallMs)
            sSinceMs = prefs.getLong(KEY_SINCE_MS, nowMs)
            sBuilt = prefs.getLong(KEY_BUILT, 0L)
            sRefused = prefs.getLong(KEY_REFUSED, 0L)
            sFailed = prefs.getLong(KEY_FAILED, 0L)
            sLastBuiltMs = prefs.getLong(KEY_LAST_BUILT_MS, -1L)
            sLastBuiltSleptMs = prefs.getLong(KEY_LAST_BUILT_SLEPT_MS, -1L)
            sFirstFailedMs = prefs.getLong(KEY_FIRST_FAILED_MS, -1L)
            sBuiltBeforeFirstFailed = prefs.getLong(KEY_BUILT_BEFORE_FIRST_FAILED, -1L)
        } else {
            sBootCount = bootCount
            sBootWallMs = bootWallMs
            sSinceMs = nowMs
            sBuilt = 0
            sRefused = 0
            sFailed = 0
            sLastBuiltMs = -1L
            sLastBuiltSleptMs = -1L
            sFirstFailedMs = -1L
            sBuiltBeforeFirstFailed = -1L
        }

        sPrefs = prefs
        save()
        AudioTrackCounts.setListener(LISTENER)
    }

    /**
     * Since the counting began this boot: e.g. {"countedMs": 129600000, "built": 5210, "refused": 31, "failed": 3,
     * "firstFailureMsAgo": 4100, "builtBeforeFirstFailure": 5210, "lastBuiltMsAgo": 4300, "sleptMsSinceLastBuilt": 0}. A time is
     * null with none. Null before init.
     */
    @JvmStatic
    @Synchronized
    @Throws(JSONException::class)
    fun build(): JSONObject? {
        if (sPrefs == null) {
            return null
        }

        val nowMs = sClock.now()
        val result = JSONObject()
        result.put("countedMs", nowMs - sSinceMs)
        result.put("built", sBuilt)
        result.put("refused", sRefused)
        result.put("failed", sFailed)
        result.put("firstFailureMsAgo", if (sFirstFailedMs >= 0) nowMs - sFirstFailedMs else JSONObject.NULL)
        result.put("builtBeforeFirstFailure", if (sFirstFailedMs >= 0) sBuiltBeforeFirstFailed else JSONObject.NULL)
        result.put("lastBuiltMsAgo", if (sLastBuiltMs >= 0) nowMs - sLastBuiltMs else JSONObject.NULL)
        result.put("sleptMsSinceLastBuilt", if (sLastBuiltMs >= 0) getSleptMs() - sLastBuiltSleptMs else JSONObject.NULL)

        return result
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun onBuilt() {
        sBuilt++
        sLastBuiltMs = sClock.now()
        sLastBuiltSleptMs = getSleptMs()
        save()
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun onRefused() {
        sRefused++
        save()
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun onFailed() {
        sFailed++

        if (sFirstFailedMs < 0) {
            sFirstFailedMs = sClock.now()
            sBuiltBeforeFirstFailed = sBuilt
        }

        save()
    }

    /**
     * Since the device booted
     */
    private fun getSleptMs(): Long {
        return Math.max(0L, sClock.now() - sUptime.now())
    }

    /**
     * The counts saved are this boot's: its boot count, or else the time it booted, the same, and saved before now (a time past now is
     * a boot's before this one, e.g. restored from a backup)
     */
    private fun isSameBoot(prefs: SharedPreferences, bootCount: Int, bootWallMs: Long, nowMs: Long): Boolean {
        if (!prefs.contains(KEY_SAVED_MS) || prefs.getLong(KEY_SAVED_MS, Long.MAX_VALUE) > nowMs) {
            return false
        }

        val savedBootCount = prefs.getInt(KEY_BOOT_COUNT, -1)

        if (bootCount >= 0 || savedBootCount >= 0) {
            return bootCount == savedBootCount
        }

        return Math.abs(prefs.getLong(KEY_BOOT_WALL_MS, Long.MIN_VALUE / 2) - bootWallMs) <= BOOT_WALL_TOLERANCE_MS
    }

    private fun readBootCount(resolver: ContentResolver): Int {
        try {
            return Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1)
        } catch (e: RuntimeException) {
            return -1
        }
    }

    /**
     * Each change: a process killed loses none of them. Async, a small file.
     */
    private fun save() {
        val prefs = sPrefs ?: return

        prefs.edit()
            .putInt(KEY_BOOT_COUNT, sBootCount)
            .putLong(KEY_BOOT_WALL_MS, sBootWallMs)
            .putLong(KEY_SINCE_MS, sSinceMs)
            .putLong(KEY_SAVED_MS, sClock.now())
            .putLong(KEY_BUILT, sBuilt)
            .putLong(KEY_REFUSED, sRefused)
            .putLong(KEY_FAILED, sFailed)
            .putLong(KEY_LAST_BUILT_MS, sLastBuiltMs)
            .putLong(KEY_LAST_BUILT_SLEPT_MS, sLastBuiltSleptMs)
            .putLong(KEY_FIRST_FAILED_MS, sFirstFailedMs)
            .putLong(KEY_BUILT_BEFORE_FIRST_FAILED, sBuiltBeforeFirstFailed)
            .apply()
    }

    /**
     * Not counting, nothing in memory: the next init reads what's saved, as a new process does
     */
    @VisibleForTesting
    @JvmStatic
    @Synchronized
    fun resetForTesting() {
        AudioTrackCounts.setListener(null)
        sPrefs = null
        sClock = VideoStarts.Clock { SystemClock.elapsedRealtime() }
        sUptime = VideoStarts.Clock { SystemClock.uptimeMillis() }
        sWallClock = VideoStarts.Clock { System.currentTimeMillis() }
    }
}
