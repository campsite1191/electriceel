package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import java.util.ArrayDeque
import java.util.ArrayList
import java.util.Locale

/**
 * When the player held its loading back (see LoadControl#shouldContinueLoading): e.g. its buffer was full, so a segment of the video
 * that started was asked for late (see VideoStarts). Told on the player's thread, read on the main one.
 */
object LoadHolds {
    /**
     * The last ones: a start only needs the ones since it was prepared
     */
    const val MAX_HOLDS = 8

    /**
     * Past it, what's buffered isn't a time: the player was told the period ended (see C#TIME_END_OF_SOURCE)
     */
    private const val MAX_BUFFERED_MS = 24 * 60 * 60 * 1_000L
    private val sHolds = ArrayDeque<Hold>()

    @VisibleForTesting
    @JvmField
    internal
    var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    /**
     * The one going on, null when the player loads
     */
    private var sOpen: Hold? = null

    private class Hold(val startMs: Long, val bufferedMs: Long, val allocatedBytes: Long) {
        var endMs = -1L
    }

    /**
     * The player decided whether to load more
     *
     * @param allocatedBytes what its buffer holds
     */
    @JvmStatic
    @Synchronized
    fun onDecision(isLoading: Boolean, bufferedDurationUs: Long, allocatedBytes: Long) {
        if (isLoading) {
            val open = sOpen

            if (open != null) {
                open.endMs = sClock.now()
                sOpen = null
            }

            return
        }

        if (sOpen == null) {
            val open = Hold(sClock.now(), bufferedDurationUs / 1_000, allocatedBytes)
            sOpen = open
            sHolds.addLast(open)

            if (sHolds.size > MAX_HOLDS) {
                sHolds.removeFirst()
            }
        }
    }

    /**
     * The player was prepared with a source (see LoadControl#onPrepared): it let go of the buffer before, so the hold going on ends,
     * and the ones before aren't of this source. Kept, the hold of the video before (e.g. its buffer full) showed in the next one's
     * start, from its prepare till its first decision to load.
     */
    @JvmStatic
    @Synchronized
    fun onPrepared() {
        val open = sOpen

        if (open != null) {
            open.endMs = sClock.now()
            sOpen = null
        }

        sHolds.clear()
    }

    /**
     * How long the player has held its loading back so far, -1 when it loads: a stall meanwhile has what it buffered, and waits for a
     * renderer that has nothing to play (see ErrorFixerController#runLongBufferingAction)
     */
    @JvmStatic
    @Synchronized
    fun getHeldMs(): Long {
        val open = sOpen

        return if (open != null) sClock.now() - open.startMs else -1L
    }

    /**
     * As a stall's details (see ErrorFixerController#onLongBuffering): loadHeldMs, how long the player has held its loading back so far
     * (null when it loads), and loadHeldBufferedMs, what it had buffered when it began to (null when not a time, e.g. to the end)
     */
    @JvmStatic
    @Synchronized
    fun addDetails(failure: PlayerFailure) {
        val open = sOpen
        val isBufferedTime = open != null && open.bufferedMs >= 0 && open.bufferedMs <= MAX_BUFFERED_MS
        val heldMs = if (open != null) sClock.now() - open.startMs else null
        val bufferedMs = if (isBufferedTime && open != null) open.bufferedMs else null

        failure.detail("loadHeldMs", heldMs)
            .detail("loadHeldBufferedMs", bufferedMs)
    }

    /**
     * The ones between the times, cut to them, as stages of a start's buffering (in the clock's time)
     */
    @JvmStatic
    @Synchronized
    fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage> {
        val result = ArrayList<VideoStart.Stage>()

        for (hold in sHolds) {
            val startMs = Math.max(hold.startMs, fromMs)
            val endMs = Math.min(if (hold.endMs >= 0) hold.endMs else toMs, toMs)

            if (endMs - startMs >= 1) {
                val megabytes = Math.round(hold.allocatedBytes / 1_000_000f)
                val detail = if (hold.bufferedMs >= 0 && hold.bufferedMs <= MAX_BUFFERED_MS)
                    String.format(Locale.US, "buffered %.1f s, %d MB", hold.bufferedMs / 1_000f, megabytes)
                else
                    String.format(Locale.US, "buffered to the end, %d MB", megabytes)

                result.add(VideoStart.Stage(VideoStarts.STAGE_LOADING_HELD, detail, 1, startMs, endMs))
            }
        }

        return result
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting(clock: VideoStarts.Clock?) {
        sHolds.clear()
        sOpen = null
        sClock = clock ?: VideoStarts.Clock { SystemClock.elapsedRealtime() }
    }
}
