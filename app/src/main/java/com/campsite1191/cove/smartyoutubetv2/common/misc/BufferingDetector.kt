package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

class BufferingDetector(callback: OnLongBuffering) {
    private var mBeginTimeMs = 0L
    private var mStartTimeMs = 0L
    private var mTotalDurationMs = 0L
    private var mHungStartMs = -1L
    private var mHopelessStallMs = -1L
    private val mOnLongBuffering = Runnable { onLongBuffering() }
    private val mCheckHungStart = Runnable { checkHungStart() }
    private val mCheckHopelessStall = Runnable { checkHopelessStall() }
    private val mCallback: OnLongBuffering = callback
    private var mIsPlayable = false

    fun interface OnLongBuffering {
        fun onLongBuffering()

        /**
         * The start hangs where waiting longer doesn't help (e.g. a request stuck in its connect): its long buffering comes now
         */
        fun isStartHung(): Boolean = false

        /**
         * A stall of a video that played, whose loads come slower than it plays and aren't failing on their connection: waiting longer
         * doesn't help, its long buffering comes now
         */
        fun isStallHopeless(): Boolean = false
    }

    fun onStartBuffering() {
        // The start's loading goes on, timed from where it began: a seek of its own before it played (a resume's, its keyframe's, see
        // ErrorFixerController#onSeekEnd) doesn't start it over. PB228QS1 XUwkOmZLyOo: the app's keyframe seek 9.8 s into a start that
        // never played began its 20 s anew, and the user left at 22.7 s with no fix tried.
        if (isStartBuffering()) {
            return
        }

        // The device's uptime: a wall clock set meanwhile (e.g. at boot) would move the totals
        val currentTimeMs = SystemClock.elapsedRealtime()

        if (mBeginTimeMs == 0L || currentTimeMs - mBeginTimeMs > BUFFERING_WINDOW_MS) {
            mBeginTimeMs = currentTimeMs
            mTotalDurationMs = 0
        }

        mStartTimeMs = currentTimeMs
        Utils.postDelayed(mOnLongBuffering, Math.max(0L, BUFFERING_DURATION_MS - mTotalDurationMs))

        if (!mIsPlayable) {
            Utils.postDelayed(mCheckHungStart, HUNG_START_MS)
        } else {
            Utils.postDelayed(mCheckHopelessStall, HOPELESS_STALL_MS)
        }
    }

    fun onStopBuffering() {
        Utils.removeCallbacks(mOnLongBuffering, mCheckHungStart, mCheckHopelessStall)

        if (!mIsPlayable) {
            // The start's own loading: it had its own timer, and the stalls after it are added up from here. XH499Y5E #2: a 29.8 s
            // start's 18 s of loading counted, and a format switch's 1.2 s rebuffer 15 s later was called a stall and reloaded.
            mBeginTimeMs = 0
            mStartTimeMs = 0
            mTotalDurationMs = 0
        } else if (mStartTimeMs > 0) {
            val stopTimeMs = SystemClock.elapsedRealtime()
            mTotalDurationMs += (stopTimeMs - mStartTimeMs)
            mStartTimeMs = 0
        }

        mIsPlayable = true
    }

    fun start() {
        mIsPlayable = false
        reset()
    }

    /**
     * Reset buffering stats
     */
    fun reset() {
        mBeginTimeMs = 0
        mStartTimeMs = 0
        mTotalDurationMs = 0
        Utils.removeCallbacks(mOnLongBuffering, mCheckHungStart, mCheckHopelessStall)
    }

    fun isPlayable(): Boolean = mIsPlayable

    /**
     * The video hasn't played since it was set (see #start), and its loading is timed (see #onStartBuffering)
     */
    fun isStartBuffering(): Boolean = !mIsPlayable && mStartTimeMs > 0

    /**
     * The start showed a frame and seeks on (see AFTER_FIRST_FRAME_MS): its long buffering comes no sooner than AFTER_FIRST_FRAME_MS
     * from now
     */
    fun onStartSeekAfterFrame() {
        if (!isStartBuffering()) {
            return
        }

        val leftMs = BUFFERING_DURATION_MS - (SystemClock.elapsedRealtime() - mStartTimeMs)

        if (leftMs < AFTER_FIRST_FRAME_MS) {
            Utils.removeCallbacks(mOnLongBuffering)
            Utils.postDelayed(mOnLongBuffering, AFTER_FIRST_FRAME_MS)
        }
    }

    /**
     * How long the start had loaded when it was found hung (see OnLongBuffering#isStartHung), -1 for a long buffering of its full time.
     * Read once, in the long buffering it came with.
     */
    fun takeHungStartMs(): Long {
        val result = mHungStartMs
        mHungStartMs = -1

        return result
    }

    /**
     * How long the stall had gone on when its loads were found too slow for it (see OnLongBuffering#isStallHopeless), -1 for a long
     * buffering of its full time. Read once, in the long buffering it came with.
     */
    fun takeHopelessStallMs(): Long {
        val result = mHopelessStallMs
        mHopelessStallMs = -1

        return result
    }

    private fun checkHopelessStall() {
        if (!mIsPlayable || mStartTimeMs <= 0) {
            return
        }

        val stallMs = SystemClock.elapsedRealtime() - mStartTimeMs

        if (mCallback.isStallHopeless()) {
            mHopelessStallMs = stallMs
            onLongBuffering()
            mHopelessStallMs = -1
        } else if (mTotalDurationMs + stallMs + HUNG_START_CHECK_MS < BUFFERING_DURATION_MS) {
            Utils.postDelayed(mCheckHopelessStall, HUNG_START_CHECK_MS)
        }
    }

    private fun checkHungStart() {
        if (!isStartBuffering()) {
            return
        }

        val loadingMs = SystemClock.elapsedRealtime() - mStartTimeMs

        if (mCallback.isStartHung()) {
            mHungStartMs = loadingMs
            onLongBuffering()
        } else if (loadingMs + HUNG_START_CHECK_MS < BUFFERING_DURATION_MS) {
            Utils.postDelayed(mCheckHungStart, HUNG_START_CHECK_MS)
        }
    }

    private fun onLongBuffering() {
        reset()
        mCallback.onLongBuffering()
        mHungStartMs = -1
    }

    companion object {
        private const val BUFFERING_WINDOW_MS = 60_000L
        private const val BUFFERING_DURATION_MS = 20_000L
        /**
         * A start that hangs where a wait doesn't help (see OnLongBuffering#isStartHung) is acted on from this far into its loading, checked
         * every HUNG_START_CHECK_MS till the long buffering's time. DMSTNYZ2 #1, WJC1078J #1: one track's first segment came and the other's
         * request hung, and the reload after 20 s played in 0.8 s; XJHG3WD3 #1-#3: TLS handshakes to the video's servers hung, 20 s a time.
         */
        @VisibleForTesting
        @JvmField
        val HUNG_START_MS = 10_000L
        private const val HUNG_START_CHECK_MS = 2_000L
        /**
         * A stall of a video that played whose loads can't keep up (see OnLongBuffering#isStallHopeless) is acted on from this far into it,
         * checked every HUNG_START_CHECK_MS till the long buffering's time. 0A4V80D1 #1: a 4K60 at 35.6 Mbps of a 50 Mbps need stalled 21.7 s
         * on a load that came at a quarter of real time, then the long buffering's lowering played 1440p with no stall.
         */
        @VisibleForTesting
        @JvmField
        val HOPELESS_STALL_MS = 10_000L
        /**
         * A start that showed a frame, then seeks to its keyframe (a resume's, see ErrorFixerController#onSeekEnd), has at least this long
         * left before its long buffering: YBVDMEDF #14, the 20 s ran out 0.3 s after the first frame, during that seek, and the reload played
         * in 0.22 s. Not its whole 20 s again: PB228QS1's keyframe seek came 9.8 s into a start that never played.
         */
        @VisibleForTesting
        @JvmField
        val AFTER_FIRST_FRAME_MS = 5_000L
    }
}
