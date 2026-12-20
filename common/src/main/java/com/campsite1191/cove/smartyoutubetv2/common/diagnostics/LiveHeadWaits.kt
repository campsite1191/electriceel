package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import androidx.media3.common.C

import java.util.ArrayDeque
import java.util.ArrayList
import java.util.Locale

/**
 * A live stream's waits for its next segment at its head (see DefaultSabrChunkSource#setLiveHeadWaitListener): its request got none,
 * the segment not there yet, and the next one waits. Shown in a start's buffering (see VideoStarts): a live start resumed at the head
 * had its first frame at 1177 ms and played at 3249 ms, with no row for the 1.25 s between (AFQQ49Z4 RJFwMQBXPUQ: a quarter of its 5 s
 * segments). Told on the loader's thread, read on the main one.
 */
object LiveHeadWaits {
    /**
     * Of a start, rows of their own: more are one row (see #take)
     */
    const val MAX_ROWS = 8

    /**
     * The last ones: a start only needs the ones since it was prepared. The shortest wait is 250 ms (DefaultSabrChunkSource), a start
     * is timed for a minute at most, two tracks.
     */
    private const val MAX_KEPT = 500
    private val sWaits = ArrayDeque<LongArray>() // {told, waitMs, trackType}

    @VisibleForTesting
    @JvmField
    internal
    var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    @JvmStatic
    @Synchronized
    fun onWait(trackType: Int, waitMs: Long) {
        sWaits.addLast(longArrayOf(sClock.now(), waitMs, trackType.toLong()))

        if (sWaits.size > MAX_KEPT) {
            sWaits.removeFirst()
        }
    }

    /**
     * The ones told between the times, from then for as long as the next request waits, cut to the end, as stages of a start's buffering
     * (in the clock's time), e.g. "video, next asked in 1250 ms". One told before is of the stream before. Past MAX_ROWS, one row from
     * the first told to the end of the last, with how many there were of each track, e.g. "12 waits, video 7, audio 5".
     */
    @JvmStatic
    @Synchronized
    fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage> {
        val told = ArrayList<LongArray>()

        for (wait in sWaits) {
            if (wait[0] >= fromMs && getEndMs(wait, toMs) - wait[0] >= 1) {
                told.add(wait)
            }
        }

        val result = ArrayList<VideoStart.Stage>()

        if (told.size <= MAX_ROWS) {
            for (wait in told) {
                val detail = String.format(Locale.US, "%s, next asked in %d ms", describeTrack(wait[2]), wait[1])
                result.add(VideoStart.Stage(VideoStarts.STAGE_LIVE_HEAD, detail, 1, wait[0], getEndMs(wait, toMs)))
            }

            return result
        }

        var videoWaits = 0
        var audioWaits = 0
        var endMs = told[0][0]

        for (wait in told) {
            endMs = Math.max(endMs, getEndMs(wait, toMs))

            if (wait[2] == C.TRACK_TYPE_VIDEO.toLong()) {
                videoWaits++
            } else if (wait[2] == C.TRACK_TYPE_AUDIO.toLong()) {
                audioWaits++
            }
        }

        val detail = String.format(Locale.US, "%d waits, video %d, audio %d", told.size, videoWaits, audioWaits)
        result.add(VideoStart.Stage(VideoStarts.STAGE_LIVE_HEAD, detail, 1, told[0][0], endMs))

        return result
    }

    private fun describeTrack(trackType: Long): String {
        return if (trackType == C.TRACK_TYPE_VIDEO.toLong()) "video"
        else if (trackType == C.TRACK_TYPE_AUDIO.toLong()) "audio"
        else "track " + trackType
    }

    /**
     * The waits told in the last ms given: a live stall with some is the stream's head standing still, its server answering that
     * the next segment isn't there yet (see ErrorFixerController#runLongBufferingAction)
     */
    @JvmStatic
    @Synchronized
    fun countWithin(windowMs: Long): Int {
        val nowMs = sClock.now()
        var result = 0

        for (wait in sWaits) {
            if (nowMs - wait[0] <= windowMs) {
                result++
            }
        }

        return result
    }

    /**
     * When the next request is sent, cut to the time
     */
    private fun getEndMs(wait: LongArray, toMs: Long): Long {
        return Math.min(wait[0] + wait[1], toMs)
    }

    /**
     * None told, on the device's clock: another package's test's
     */
    @VisibleForTesting
    @JvmStatic
    fun resetForTesting() {
        resetForTesting(null)
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting(clock: VideoStarts.Clock?) {
        sWaits.clear()
        sClock = clock ?: VideoStarts.Clock { SystemClock.elapsedRealtime() }
    }
}
