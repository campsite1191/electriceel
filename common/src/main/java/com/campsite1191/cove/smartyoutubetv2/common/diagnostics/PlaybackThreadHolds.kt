package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import org.json.JSONException
import org.json.JSONObject

/**
 * How long the player's playback thread was held lately (a message of it ran that long, or it was kept from running), and the runtime's
 * garbage collections then: told with frame drops (see #addDetails). 8GM3WZN2: a frame drop's record had the main thread's longest hold
 * only, so a renderer that stood still while a chunk landed on its thread couldn't be told from a decoder that can't keep up.
 * <p>
 * A probe is posted to the playback thread every PROBE_MS, one at a time, from a thread of its own while a player is set (see #start):
 * how late it ran is how long the thread was held before it. The collections are sampled once a second. Kept per second for
 * SECONDS_KEPT.
 */
object PlaybackThreadHolds {
    @VisibleForTesting
    internal const val PROBE_MS = 100L
    private const val GC_SAMPLE_MS = 1_000L
    @VisibleForTesting
    internal const val SECONDS_KEPT = 30
    private val GC_STATS = arrayOf("art.gc.gc-count", "art.gc.gc-time", "art.gc.blocking-gc-count", "art.gc.blocking-gc-time")
    private val GC_NAMES = arrayOf("count", "timeMs", "blockingCount", "blockingTimeMs")

    @VisibleForTesting
    @JvmField
    internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    /**
     * By second (the clock's time / 1000) modulo SECONDS_KEPT: the second it holds, -1 for none; the longest lateness of a probe that
     * ran in it
     */
    private val sSeconds = LongArray(SECONDS_KEPT)
    private val sLongestMs = LongArray(SECONDS_KEPT)

    /**
     * By second as above: the collections' stats (see GC_STATS) sampled in it, null for none
     */
    private val sGc = arrayOfNulls<LongArray>(SECONDS_KEPT)

    /**
     * When the probe in flight was posted, -1 for none: held now, the thread is late by the time since
     */
    private var sPostedAtMs = -1L
    private var sWatchHandler: Handler? = null
    private var sPlaybackHandler: Handler? = null
    private val sTick = Runnable { tick() }
    private var sLastGcSampleMs = -1L

    init {
        reset()
    }

    /**
     * The player's playback thread is watched from now on (a new player's replaces the one before's). On the main thread.
     */
    @JvmStatic
    @Synchronized
    fun start(playbackLooper: Looper?) {
        if (playbackLooper == null) {
            return
        }

        if (sWatchHandler == null) {
            val thread = HandlerThread("PlaybackThreadWatch")
            thread.start()
            sWatchHandler = Handler(thread.looper)
        }

        val watchHandler = sWatchHandler!!
        sPlaybackHandler = Handler(playbackLooper)
        sPostedAtMs = -1L
        watchHandler.removeCallbacks(sTick)
        watchHandler.post(sTick)
    }

    /**
     * The player is released: not watched till another is set
     */
    @JvmStatic
    @Synchronized
    fun stop() {
        sPlaybackHandler = null
        sPostedAtMs = -1L

        sWatchHandler?.removeCallbacks(sTick)
    }

    private fun tick() {
        val nowMs = sClock.now()

        val playbackHandler = synchronized(PlaybackThreadHolds::class.java) {
            val handler = sPlaybackHandler
            val watchHandler = sWatchHandler

            if (handler == null || watchHandler == null) {
                return
            }

            watchHandler.postDelayed(sTick, PROBE_MS)
            handler
        }

        if (sLastGcSampleMs < 0 || nowMs - sLastGcSampleMs >= GC_SAMPLE_MS) {
            sLastGcSampleMs = nowMs
            onGcSample(nowMs, readGcStats())
        }

        synchronized(PlaybackThreadHolds::class.java) {
            // The one before hasn't run yet: the thread is held, and its lateness grows till it does
            if (sPostedAtMs >= 0) {
                return
            }

            val postedAtMs = nowMs
            sPostedAtMs = postedAtMs

            if (!playbackHandler.post { onProbe(postedAtMs, sClock.now()) }) {
                // Its looper quit (the player released)
                sPostedAtMs = -1L
            }
        }
    }

    /**
     * A probe posted at a time ran at another, on the playback thread
     */
    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun onProbe(postedAtMs: Long, ranAtMs: Long) {
        if (sPostedAtMs == postedAtMs) {
            sPostedAtMs = -1L
        }

        val index = indexOf(ranAtMs)
        val lateMs = Math.max(0L, ranAtMs - postedAtMs)
        sLongestMs[index] = Math.max(sLongestMs[index], lateMs)
    }

    /**
     * The collections' stats (see GC_STATS) at a time, null for not known
     */
    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun onGcSample(atMs: Long, stats: LongArray?) {
        if (stats == null) {
            return
        }

        val index = indexOf(atMs)

        // The first of its second: the window from it has what ran in the second after
        if (sGc[index] == null) {
            sGc[index] = stats
        }
    }

    /**
     * Of the last windowMs, as a frame drop's details: playbackThreadHoldMs, the longest the playback thread was held (one held still
     * counted), and gc, the collections that ran then, {"count", "timeMs", "blockingCount", "blockingTimeMs"} (null when not known)
     */
    @JvmStatic
    @Synchronized
    fun addDetails(failure: PlayerFailure, windowMs: Long) {
        val nowMs = sClock.now()
        val fromSecond = (nowMs - windowMs) / 1_000
        val nowSecond = nowMs / 1_000
        var longestMs = if (sPostedAtMs >= 0) nowMs - sPostedAtMs else 0L
        var isWatched = sPostedAtMs >= 0
        var firstGc: LongArray? = null
        var firstGcSecond = Long.MAX_VALUE

        for (i in 0 until SECONDS_KEPT) {
            val second = sSeconds[i]

            if (second < fromSecond || second > nowSecond) {
                continue
            }

            isWatched = true
            longestMs = Math.max(longestMs, sLongestMs[i])

            if (sGc[i] != null && second < firstGcSecond) {
                firstGcSecond = second
                firstGc = sGc[i]
            }
        }

        if (!isWatched) {
            return
        }

        failure.detail("playbackThreadHoldMs", longestMs)
        val nowGc = if (firstGc != null) readGcStats() else null

        if (firstGc == null || nowGc == null) {
            return
        }

        try {
            val gc = JSONObject()

            for (i in GC_NAMES.indices) {
                if (firstGc[i] >= 0 && nowGc[i] >= 0) {
                    gc.put(GC_NAMES[i], Math.max(0L, nowGc[i] - firstGc[i]))
                }
            }

            if (gc.length() > 0) {
                failure.detail("gc", gc)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }
    }

    /**
     * The slot of the time's second, cleared when it held an older one
     */
    private fun indexOf(atMs: Long): Int {
        val second = atMs / 1_000
        val index = (second % SECONDS_KEPT).toInt()

        if (sSeconds[index] != second) {
            sSeconds[index] = second
            sLongestMs[index] = 0L
            sGc[index] = null
        }

        return index
    }

    /**
     * The runtime's stats (see GC_STATS), -1 for one not told; null when none is (e.g. the tests' JVM)
     */
    @VisibleForTesting
    @JvmStatic
    internal fun readGcStats(): LongArray? {
        val result = LongArray(GC_STATS.size)
        var hasAny = false

        for (i in GC_STATS.indices) {
            result[i] = -1L

            try {
                val value = Debug.getRuntimeStat(GC_STATS[i])

                if (value != null) {
                    result[i] = value.trim().toLong()
                    hasAny = true
                }
            } catch (e: RuntimeException) {
                // Not told as a number, or not at all
            } catch (e: LinkageError) {
            }
        }

        return if (hasAny) result else null
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun reset() {
        for (i in 0 until SECONDS_KEPT) {
            sSeconds[i] = -1L
            sLongestMs[i] = 0
            sGc[i] = null
        }

        sPostedAtMs = -1L
    }
}
