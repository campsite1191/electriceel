package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import kotlin.math.max

/**
 * Steps a paused video forward one frame at a time, by an exact seek to the next frame's time
 * (Media3 has no renderer frame-step message: each step decodes from the previous keyframe).
 * The player's clock moves with the step, so no sync is needed after.
 */
class FrameStepper(private val listener: Listener) {
    private val handler = Handler(Looper.getMainLooper())
    private val period = Timeline.Period()
    private val waitForStep = Runnable { waitForStep() }
    private val sync = Runnable { sync() }
    private var player: ExoPlayer? = null
    private var renderer: DebugInfoMediaCodecVideoRenderer? = null
    private var lastRequest = 0
    private var collectedRequest = 0
    private var lastClearedRequest = 0
    private var lastProgressTimeMs = 0L
    private var framePresentationTimeUs = C.TIME_UNSET

    fun interface Listener {
        /**
         * @param positionMs position of the stepped frame, or -1 once the player's own position is right again
         */
        fun onFramePositionChanged(positionMs: Long)
    }

    fun setPlayer(player: ExoPlayer?, renderer: DebugInfoMediaCodecVideoRenderer?) {
        reset()
        this.player = player
        this.renderer = renderer
    }

    /**
     * Pauses (if playing) and shows the next frame.
     */
    fun stepForward() {
        val player = player ?: return
        val renderer = renderer ?: return
        val frameRate = renderer.getStreamFrameRate()

        if (frameRate <= 0 ||
            (player.playbackState != Player.STATE_READY && player.playbackState != Player.STATE_BUFFERING)
        ) {
            return
        }

        handler.removeCallbacks(sync)

        if (player.playWhenReady) {
            player.playWhenReady = false
        }

        val frameDurationUs = Math.round(1_000_000f / frameRate).toLong()
        val targetWindowUs = player.currentPosition * 1000 + frameDurationUs
        framePresentationTimeUs = targetWindowUs - periodPositionInWindowUs
        lastRequest++
        lastProgressTimeMs = SystemClock.uptimeMillis()

        val seekParameters = player.getSeekParameters()
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo(targetWindowUs / 1000)
        player.setSeekParameters(seekParameters)

        handler.removeCallbacks(waitForStep)
        handler.postDelayed(waitForStep, WAKE_INTERVAL_MS)
    }

    /**
     * Position of the frame on screen while stepping has moved it past the player's own position, otherwise -1.
     */
    fun getPositionMs(): Long {
        val positionUs = windowPositionUs

        return if (positionUs != C.TIME_UNSET) positionUs / 1_000 else -1
    }

    /**
     * Call when playback is requested. Moves the clock to the stepped frame,
     * or the audio would replay the stepped part while the video holds still.
     */
    fun onPlay() {
        handler.removeCallbacks(waitForStep)
        collectSteppedFrame()
        // Right away, so the playback thread gets it straight after the play request: until then, the audio plays from the old clock
        sync()
    }

    /**
     * Call on every seek (position discontinuity). A seek makes the stepped frame irrelevant. Syncs report none.
     */
    fun onSeek() {
        handler.removeCallbacks(waitForStep)
        clearSteppedFrame()
    }

    /**
     * Forgets any stepping, e.g. when another video opens.
     */
    fun reset() {
        handler.removeCallbacks(waitForStep)
        clearSteppedFrame()
    }

    private fun waitForStep() {
        val player = player ?: return
        if (renderer == null) {
            return
        }

        if (collectSteppedFrame()) {
            lastProgressTimeMs = SystemClock.uptimeMillis()
            listener.onFramePositionChanged(getPositionMs())
        }

        // Done once the seek landed on the stepped frame and it was collected
        if (collectedRequest != lastRequest) {
            val timeoutMs =
                if (player.playbackState == Player.STATE_BUFFERING) STEP_TIMEOUT_BUFFERING_MS else STEP_TIMEOUT_MS

            if (SystemClock.uptimeMillis() - lastProgressTimeMs < timeoutMs) {
                // The seek's decode is still going. Paused, the player would only look again in a second.
                // No sync meanwhile: one that falls back to a seek would drop the steps still to show.
                handler.postDelayed(waitForStep, WAKE_INTERVAL_MS)
                return
            }
        }

        if (framePresentationTimeUs != C.TIME_UNSET) {
            if (getPositionMs() - player.currentPosition >= MAX_UNSYNCED_MS) {
                sync()
            } else {
                handler.removeCallbacks(sync)
                handler.postDelayed(sync, SYNC_DELAY_MS)
            }
        }
    }

    /**
     * @return true if the seek landed on the stepped frame since the last call
     */
    private fun collectSteppedFrame(): Boolean {
        val player = player ?: return false

        if (renderer == null || collectedRequest == lastRequest || framePresentationTimeUs == C.TIME_UNSET) {
            return false
        }

        // Requested before a seek or another reset, so it shows a frame from before it
        if (lastRequest <= lastClearedRequest) {
            return false
        }

        if (getPositionMs() < 0 || player.currentPosition < getPositionMs()) {
            return false
        }

        collectedRequest = lastRequest

        return true
    }

    private fun sync() {
        handler.removeCallbacks(sync)

        // The stepping seek already moved the player's clock to the stepped frame: nothing to sync.
        clearSteppedFrame()
    }

    private fun clearSteppedFrame() {
        handler.removeCallbacks(sync)
        lastClearedRequest = lastRequest

        if (framePresentationTimeUs == C.TIME_UNSET) {
            return
        }

        framePresentationTimeUs = C.TIME_UNSET
        listener.onFramePositionChanged(-1)
    }

    private val windowPositionUs: Long
        get() {
            val player = player ?: return C.TIME_UNSET
            if (framePresentationTimeUs == C.TIME_UNSET) {
                return C.TIME_UNSET
            }

            // The renderer works in period time, the player's position is window time
            return max(0L, framePresentationTimeUs + periodPositionInWindowUs)
        }

    private val periodPositionInWindowUs: Long
        get() {
            val player = player ?: return 0
            val timeline = player.currentTimeline

            return if (timeline.isEmpty) {
                0
            } else {
                timeline.getPeriod(player.currentPeriodIndex, period).positionInWindowUs
            }
        }

    private companion object {
        const val WAKE_INTERVAL_MS = 10L

        // How long a step may go without landing before it's given up on (e.g. at the end of the video). Longer while buffering:
        // a seek decodes from the keyframe first, which takes seconds for 4K.
        const val STEP_TIMEOUT_MS = 1_000L
        const val STEP_TIMEOUT_BUFFERING_MS = 10_000L

        // A sync that falls back to a seek delays a step made meanwhile, so it waits for a real pause, not the gap between clicks
        const val SYNC_DELAY_MS = 3_000L

        // The player buffers ahead of its own position, which stepping leaves behind. Below the smallest buffer (5s), or
        // stepping on (holding the key) would run the buffer dry and stall.
        const val MAX_UNSYNCED_MS = 3_000L
    }
}
