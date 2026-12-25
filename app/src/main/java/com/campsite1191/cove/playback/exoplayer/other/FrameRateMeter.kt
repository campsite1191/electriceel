package com.campsite1191.cove.playback.exoplayer.other
import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.Renderer
import com.campsite1191.cove.util.Utils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock


/**
 * A video's real frame rate, timed from its frames as they're loaded, before they play (see ChunkSampleStream#videoSampleListenerFactory):
 * YouTube tells 59.94 and 60 as 60 alike (29.97 as 30, 23.976 as 24), and a display at the other one repeats or skips a frame every
 * 16.7 s (see AutoFrameRateHelper#getPlayFrameRate).<br></br>
 * Timed from a keyframe over frames of one format, in a row: 1 s of them, or 3 s of a WebM's, whose times are of whole ms (59.94 against
 * 60 is 3 ms in 3 s). Known only near a common rate (not e.g. a variable one), and snapped to it. A stream's own, so a player's.
 */
class FrameRateMeter {
    private val stateLock = ReentrantLock()
    /**
     * Of each format (see Format#id)
     */
    private val runs = HashMap<String, Run>()
    private val measured = HashMap<String, Measured>()

    /**
     * The format's frame rate, or if not timed, the one of another format told at the same rate (e.g. the 720p of a 1080p): the video's
     * formats are made from one source.
     *
     * @param formatFrameRate the format's own (see Format#frameRate)
     * @return 0 if not known
     */
    fun getFrameRate(formatId: String?, formatFrameRate: Float): Float = stateLock.withLock {
        val measured = measured[toKey(formatId)]

        if (measured != null) {
            return@withLock measured.frameRate
        }

        for (other in this.measured.values) {
            if (formatFrameRate > 0 && other.formatFrameRate == formatFrameRate) {
                return@withLock other.frameRate
            }
        }

        0f
    }

    fun onSampleQueued(timeUs: Long, flags: Int, format: Format?) {
        val isChanged: Boolean

        (stateLock).withLock {
            isChanged = onSample(timeUs, (flags and C.BUFFER_FLAG_KEY_FRAME) != 0, format)
        }

        val onMeasured = onMeasuredCallback

        if (isChanged && onMeasured != null) {
            Utils.post(onMeasured)
        }
    }

    fun onReset() = stateLock.withLock {
        // The frames queued are let go: timed again from the next keyframe. The rates known stay, the formats' whatever time they're from.
        runs.clear()
    }

    /**
     * @return true if the format's rate is known now or changed
     */
    private fun onSample(timeUs: Long, isKeyframe: Boolean, format: Format?): Boolean {
        val key = toKey(format?.id)
        val run = runs.getOrPut(key) { Run() }

        if (run.firstUs != C.TIME_UNSET && (timeUs - run.lastUs > MAX_GAP_US || run.firstUs - timeUs > MAX_GAP_US)) {
            run.firstUs = C.TIME_UNSET
        }

        if (run.firstUs == C.TIME_UNSET) {
            // From a keyframe: no frame shown after it came before it
            if (!isKeyframe) {
                return false
            }

            run.firstUs = timeUs
            run.lastUs = timeUs
            run.samples = 0
            run.isWholeMs = true
            run.latestCount = 0
        }

        run.firstUs = min(run.firstUs, timeUs)
        run.lastUs = max(run.lastUs, timeUs)
        run.samples++
        run.isWholeMs = run.isWholeMs and (timeUs % 1_000 == 0L)
        addLatest(run, timeUs)

        if (run.latestCount < run.latestUs.size) {
            return false
        }

        // Up to the earliest of the latest, all frames came: they're timed
        val untilUs = run.latestUs[0]
        val spanUs = untilUs - run.firstUs

        if (spanUs < (if (run.isWholeMs) MIN_SPAN_US else MIN_FINE_SPAN_US)) {
            return false
        }

        val rate = snap((run.samples - MAX_REORDERED - 1) * 1_000_000f / spanUs)

        if (rate <= 0) {
            return false
        }

        val known = measured[key]

        if (known != null && known.frameRate == rate) {
            return false
        }

        measured[key] = Measured(rate, if (format != null && format.frameRate > 0) format.frameRate else 0f)

        return true
    }

    private class Run {
        /**
         * Of the keyframe timed from, C#TIME_UNSET till one comes
         */
        var firstUs = C.TIME_UNSET
        var lastUs = 0L

        /**
         * Since the keyframe, it with them
         */
        var samples = 0
        var isWholeMs = false

        /**
         * The latest times (see MAX_REORDERED), the earliest first
         */
        val latestUs = LongArray(MAX_REORDERED + 1)
        var latestCount = 0
    }

    private class Measured(
        val frameRate: Float,
        /**
         * The format's own (see Format#frameRate)
         */
        val formatFrameRate: Float
    )

    companion object {
        /**
         * Frames timed over this at least, times of whole ms: 1 ms off in 3 s is 0.033% (see MAX_ERROR)
         */
        private const val MIN_SPAN_US = 3_000_000L

        /**
         * Frames timed over this at least, finer times (e.g. an MP4's)
         */
        private const val MIN_FINE_SPAN_US = 1_000_000L

        /**
         * A frame of the format this far after the latest, or this far before the first, starts the timing again: not of the run (e.g. a
         * seek, or the format loaded again from later on). Frames are 42 ms apart at 24 fps.
         */
        private const val MAX_GAP_US = 250_000L

        /**
         * Frames come before ones they're shown before at most (e.g. AVC's B-frames): this many of the latest aren't timed, a frame before
         * them may still come
         */
        private const val MAX_REORDERED = 8

        /**
         * The rates videos are made at
         */
        private val RATES = floatArrayOf(23.976f, 24f, 25f, 29.97f, 30f, 47.952f, 48f, 50f, 59.94f, 60f, 100f, 119.88f, 120f)

        /**
         * Off a rate by this much at most: 59.94 against 60 is 0.1%, so it's never taken for the other
         */
        private const val MAX_ERROR = 0.0004f

        @Volatile
        private var onMeasuredCallback: Runnable? = null

        /**
         * Times each video stream's frames with the AFR on (see PlayerData#isAfrEnabled), read as a stream is made: with it off, nothing
         */
        fun install(context: Context) {
            // Media3 has no sample-queue listener hook to time frames from: the AFR falls back
            // to the format's own frame rate (see AutoFrameRateHelper#getPlayFrameRate).
        }

        /**
         * Told on the main thread when a format's rate is known or changes (see AutoFrameRateController): it may be another player's
         */
        fun updateOnMeasured(onMeasured: Runnable?) {
            onMeasuredCallback = onMeasured
        }

        /**
         * The meter of the stream the renderer plays, null if none (e.g. the AFR off when it was made, or not a stream of chunks)
         */
        fun of(renderer: Renderer?): FrameRateMeter? {
            // No sample-queue hook on Media3 to hang a meter on (see install).
            return null
        }

        /**
         * Keeps the latest times, the earliest first
         */
        private fun addLatest(run: Run, timeUs: Long) {
            val latest = run.latestUs
            var count = run.latestCount

            if (count == latest.size) {
                if (timeUs <= latest[0]) {
                    return
                }

                // The earliest drops out
                System.arraycopy(latest, 1, latest, 0, count - 1)
                count--
            }

            var i = count

            while (i > 0 && latest[i - 1] > timeUs) {
                latest[i] = latest[i - 1]
                i--
            }

            latest[i] = timeUs
            run.latestCount = count + 1
        }

        /**
         * @return the common rate near this one, 0 if none
         */
        @VisibleForTesting
        fun snap(rate: Float): Float {
            for (common in RATES) {
                if (abs(rate - common) <= common * MAX_ERROR) {
                    return common
                }
            }

            return 0f
        }

        private fun toKey(formatId: String?): String = formatId ?: ""
    }
}
