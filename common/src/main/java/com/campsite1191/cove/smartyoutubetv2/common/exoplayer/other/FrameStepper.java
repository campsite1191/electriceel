package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.SeekParameters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.Timeline;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer;

/**
 * Steps a paused video forward one frame at a time, by an exact seek to the next frame's time
 * (Media3 has no renderer frame-step message: each step decodes from the previous keyframe).
 * The player's clock moves with the step, so no sync is needed after.
 */
public class FrameStepper {
    private static final long WAKE_INTERVAL_MS = 10;
    // How long a step may go without landing before it's given up on (e.g. at the end of the video). Longer while buffering:
    // a seek decodes from the keyframe first, which takes seconds for 4K.
    private static final long STEP_TIMEOUT_MS = 1_000;
    private static final long STEP_TIMEOUT_BUFFERING_MS = 10_000;
    // A sync that falls back to a seek delays a step made meanwhile, so it waits for a real pause, not the gap between clicks
    private static final long SYNC_DELAY_MS = 3_000;
    // The player buffers ahead of its own position, which stepping leaves behind. Below the smallest buffer (5s), or
    // stepping on (holding the key) would run the buffer dry and stall.
    private static final long MAX_UNSYNCED_MS = 3_000;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Timeline.Period mPeriod = new Timeline.Period();
    private final Runnable mWaitForStep = this::waitForStep;
    private final Runnable mSync = this::sync;
    private final Listener mListener;
    private ExoPlayer mPlayer;
    private DebugInfoMediaCodecVideoRenderer mRenderer;
    private int mLastRequest;
    private int mCollectedRequest;
    private int mLastClearedRequest;
    private long mLastProgressTimeMs;
    private long mFramePresentationTimeUs = C.TIME_UNSET;

    public interface Listener {
        /**
         * @param positionMs position of the stepped frame, or -1 once the player's own position is right again
         */
        void onFramePositionChanged(long positionMs);
    }

    public FrameStepper(Listener listener) {
        mListener = listener;
    }

    public void setPlayer(@Nullable ExoPlayer player, @Nullable DebugInfoMediaCodecVideoRenderer renderer) {
        reset();
        mPlayer = player;
        mRenderer = renderer;
    }

    /**
     * Pauses (if playing) and shows the next frame.
     */
    public void stepForward() {
        float frameRate = mRenderer != null ? mRenderer.getStreamFrameRate() : 0;

        if (mPlayer == null || mRenderer == null || frameRate <= 0 ||
                (mPlayer.getPlaybackState() != Player.STATE_READY && mPlayer.getPlaybackState() != Player.STATE_BUFFERING)) {
            return;
        }

        mHandler.removeCallbacks(mSync);

        if (mPlayer.getPlayWhenReady()) {
            mPlayer.setPlayWhenReady(false);
        }

        long frameDurationUs = Math.round(1_000_000f / frameRate);
        long targetWindowUs = mPlayer.getCurrentPosition() * 1000 + frameDurationUs;
        mFramePresentationTimeUs = targetWindowUs - getPeriodPositionInWindowUs();
        mLastRequest++;
        mLastProgressTimeMs = SystemClock.uptimeMillis();

        SeekParameters seekParameters = mPlayer.getSeekParameters();
        mPlayer.setSeekParameters(SeekParameters.EXACT);
        mPlayer.seekTo(targetWindowUs / 1000);
        mPlayer.setSeekParameters(seekParameters);

        mHandler.removeCallbacks(mWaitForStep);
        mHandler.postDelayed(mWaitForStep, WAKE_INTERVAL_MS);
    }

    /**
     * Position of the frame on screen while stepping has moved it past the player's own position, otherwise -1.
     */
    public long getPositionMs() {
        long positionUs = getWindowPositionUs();

        return positionUs != C.TIME_UNSET ? positionUs / 1_000 : -1;
    }

    /**
     * Call when playback is requested. Moves the clock to the stepped frame,
     * or the audio would replay the stepped part while the video holds still.
     */
    public void onPlay() {
        mHandler.removeCallbacks(mWaitForStep);
        collectSteppedFrame();
        // Right away, so the playback thread gets it straight after the play request: until then, the audio plays from the old clock
        sync();
    }

    /**
     * Call on every seek (position discontinuity). A seek makes the stepped frame irrelevant. Syncs report none.
     */
    public void onSeek() {
        mHandler.removeCallbacks(mWaitForStep);
        clearSteppedFrame();
    }

    /**
     * Forgets any stepping, e.g. when another video opens.
     */
    public void reset() {
        mHandler.removeCallbacks(mWaitForStep);
        clearSteppedFrame();
    }

    private void waitForStep() {
        if (mPlayer == null || mRenderer == null) {
            return;
        }

        if (collectSteppedFrame()) {
            mLastProgressTimeMs = SystemClock.uptimeMillis();
            mListener.onFramePositionChanged(getPositionMs());
        }

        // Done once the seek landed on the stepped frame and it was collected
        if (mCollectedRequest != mLastRequest) {
            long timeoutMs = mPlayer.getPlaybackState() == Player.STATE_BUFFERING ? STEP_TIMEOUT_BUFFERING_MS : STEP_TIMEOUT_MS;

            if (SystemClock.uptimeMillis() - mLastProgressTimeMs < timeoutMs) {
                // The seek's decode is still going. Paused, the player would only look again in a second.
                // No sync meanwhile: one that falls back to a seek would drop the steps still to show.
                mHandler.postDelayed(mWaitForStep, WAKE_INTERVAL_MS);
                return;
            }
        }

        if (mFramePresentationTimeUs != C.TIME_UNSET) {
            if (getPositionMs() - mPlayer.getCurrentPosition() >= MAX_UNSYNCED_MS) {
                sync();
            } else {
                mHandler.removeCallbacks(mSync);
                mHandler.postDelayed(mSync, SYNC_DELAY_MS);
            }
        }
    }

    /**
     * @return true if the seek landed on the stepped frame since the last call
     */
    private boolean collectSteppedFrame() {
        if (mRenderer == null || mCollectedRequest == mLastRequest || mFramePresentationTimeUs == C.TIME_UNSET) {
            return false;
        }

        // Requested before a seek or another reset, so it shows a frame from before it
        if (mLastRequest <= mLastClearedRequest) {
            return false;
        }

        if (getPositionMs() < 0 || mPlayer.getCurrentPosition() < getPositionMs()) {
            return false;
        }

        mCollectedRequest = mLastRequest;

        return true;
    }

    private void sync() {
        mHandler.removeCallbacks(mSync);

        // The stepping seek already moved the player's clock to the stepped frame: nothing to sync.
        clearSteppedFrame();
    }

    private void clearSteppedFrame() {
        mHandler.removeCallbacks(mSync);
        mLastClearedRequest = mLastRequest;

        if (mFramePresentationTimeUs == C.TIME_UNSET) {
            return;
        }

        mFramePresentationTimeUs = C.TIME_UNSET;
        mListener.onFramePositionChanged(-1);
    }

    private long getWindowPositionUs() {
        if (mFramePresentationTimeUs == C.TIME_UNSET || mPlayer == null) {
            return C.TIME_UNSET;
        }

        // The renderer works in period time, the player's position is window time
        return Math.max(0, mFramePresentationTimeUs + getPeriodPositionInWindowUs());
    }

    private long getPeriodPositionInWindowUs() {
        Timeline timeline = mPlayer.getCurrentTimeline();

        return timeline.isEmpty() ? 0 :
                timeline.getPeriod(mPlayer.getCurrentPeriodIndex(), mPeriod).getPositionInWindowUs();
    }
}
