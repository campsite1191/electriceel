package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import java.util.ArrayDeque
import java.util.ArrayList
import java.util.Locale

/**
 * The waits SABR's server asked for (see SabrStream#setBackoffListener). One under 15 s isn't waited (see SabrExtractorInput), so a
 * segment asked for in it may be answered late, unless it's the answer to an init request that brought no init segment, which is
 * waited (see DefaultSabrChunkSource#maybeWaitForInit): shown in a start's buffering (see VideoStarts). Told on the loader's thread,
 * read on the main one.
 */
object ServerBackoffs {
    /**
     * Of a start, rows of their own: more are one row, the hold (see #take)
     */
    const val MAX_BACKOFFS = 8

    /**
     * The last ones: a start only needs the ones since it was prepared, all of them, to tell how long the server held it and how often
     * it was asked meanwhile. Only the last 8 were kept, and every start of a WEB stream on a DuneHD showed 8, counting down to the
     * same moment after seconds with no row (KKSJMSQX): any told before them were gone. A start is given up after 15 s.
     */
    private const val MAX_KEPT = 1_000
    private val sBackoffs = ArrayDeque<LongArray>() // {told, asked}

    @VisibleForTesting
    @JvmField
    internal
    var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

    @JvmStatic
    @Synchronized
    fun onBackoff(backoffMs: Int) {
        sBackoffs.addLast(longArrayOf(sClock.now(), backoffMs.toLong()))

        if (sBackoffs.size > MAX_KEPT) {
            sBackoffs.removeFirst()
        }
    }

    /**
     * The ones told between the times, from then for as long as asked, cut to the end, as stages of a start's buffering (in the
     * clock's time). One told before is of the stream before. Past MAX_BACKOFFS, one row: the server held the start, from the first
     * told to the end of the last, with how many there were and the first and last waits asked, e.g. "57 waits, first 3990 ms asked,
     * last 7 ms asked".
     */
    @JvmStatic
    @Synchronized
    fun take(fromMs: Long, toMs: Long): List<VideoStart.Stage> {
        val told = ArrayList<LongArray>()

        for (backoff in sBackoffs) {
            val startMs = backoff[0]

            if (startMs >= fromMs && getEndMs(backoff, toMs) - startMs >= 1) {
                told.add(backoff)
            }
        }

        val result = ArrayList<VideoStart.Stage>()

        if (told.size <= MAX_BACKOFFS) {
            for (backoff in told) {
                result.add(VideoStart.Stage(VideoStarts.STAGE_SERVER_BACKOFF, String.format(Locale.US, "%d ms asked", backoff[1]), 1,
                    backoff[0], getEndMs(backoff, toMs)))
            }

            return result
        }

        val first = told[0]
        val last = told[told.size - 1]
        var endMs = first[0]

        for (backoff in told) {
            endMs = Math.max(endMs, getEndMs(backoff, toMs))
        }

        // The oldest kept is of this start: more were told before it
        val oldest = sBackoffs.peekFirst()
        val isCut = sBackoffs.size >= MAX_KEPT && oldest != null && oldest[0] >= fromMs
        val detail = String.format(Locale.US, "%d%s waits, first %d ms asked, last %d ms asked", told.size, if (isCut) "+" else "", first[1],
            last[1])
        result.add(VideoStart.Stage(VideoStarts.STAGE_SERVER_HOLD, detail, 1, first[0], endMs))

        return result
    }

    /**
     * When the wait asked for ends, cut to the time
     */
    private fun getEndMs(backoff: LongArray, toMs: Long): Long {
        return Math.min(backoff[0] + backoff[1], toMs)
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting(clock: VideoStarts.Clock?) {
        sBackoffs.clear()
        sClock = clock ?: VideoStarts.Clock { SystemClock.elapsedRealtime() }
    }
}
