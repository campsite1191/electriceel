package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import androidx.media3.exoplayer.LoadControl;
import androidx.media3.exoplayer.analytics.PlayerId;
import androidx.media3.exoplayer.source.TrackGroupArray;
import androidx.media3.exoplayer.trackselection.ExoTrackSelection;
import androidx.media3.exoplayer.upstream.Allocator;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.LoadHolds;

/**
 * The player's load control, whose decisions not to load are told to the timing of video starts (see LoadHolds). A source that loads to
 * be prepared always loads till its tracks are selected (see #shouldContinueLoading).
 * On Media3's LoadControl: the player calls the PlayerId/Parameters forms, whose interface defaults delegate to the deprecated
 * no-arg ones and throw there, so they are the ones overridden here.
 */
final class TimedLoadControl implements LoadControl {
    private final LoadControl mLoadControl;
    /**
     * Since the player was prepared or stopped: the tracks were selected, so the byte target is the buffer's (see
     * DefaultLoadControl#onTracksSelected)
     */
    private volatile boolean mIsTracksSelected;

    TimedLoadControl(LoadControl loadControl) {
        mLoadControl = loadControl;
    }

    @Override
    public void onPrepared(PlayerId playerId) {
        mIsTracksSelected = false;
        mLoadControl.onPrepared(playerId);
        LoadHolds.onPrepared();
    }

    @Override
    public void onTracksSelected(Parameters parameters, TrackGroupArray trackGroups, ExoTrackSelection[] trackSelections) {
        mLoadControl.onTracksSelected(parameters, trackGroups, trackSelections);
        mIsTracksSelected = true;
    }

    @Override
    public void onStopped(PlayerId playerId) {
        mIsTracksSelected = false;
        mLoadControl.onStopped(playerId);
    }

    @Override
    public void onReleased(PlayerId playerId) {
        mIsTracksSelected = false;
        mLoadControl.onReleased(playerId);
    }

    @Override
    public Allocator getAllocator(PlayerId playerId) {
        return mLoadControl.getAllocator(playerId);
    }

    @Override
    public long getBackBufferDurationUs(PlayerId playerId) {
        return mLoadControl.getBackBufferDurationUs(playerId);
    }

    @Override
    public boolean retainBackBufferFromKeyframe(PlayerId playerId) {
        return mLoadControl.retainBackBufferFromKeyframe(playerId);
    }

    @Override
    public boolean shouldContinueLoading(Parameters parameters) {
        boolean isLoading = mLoadControl.shouldContinueLoading(parameters);
        long bufferedDurationUs = parameters.bufferedDurationUs;

        // Asked before the tracks are selected, the source still preparing: DefaultLoadControl's byte target is 0 till they are (see
        // DefaultLoadControl#reset), reached at 0 bytes, and the high buffers put the bytes before the time (see
        // ExoPlayerInitializer#applyByteLimit), so it says no. A DASH or SABR source is prepared without loading, an HLS one loads
        // its first segment to learn its tracks: with the high-bitrate HLS merged in (dash+hls), it never was. 20TP218P: four starts
        // after its playlists loaded, "loading held, buffered 0.0 s, 0 MB" for 11-59 s each, none played.
        if (!isLoading && !mIsTracksSelected) {
            isLoading = true;
        }
        LoadHolds.onDecision(isLoading, bufferedDurationUs, mLoadControl.getAllocator(parameters.playerId).getTotalBytesAllocated());

        return isLoading;
    }

    @Override
    public boolean shouldStartPlayback(Parameters parameters) {
        return mLoadControl.shouldStartPlayback(parameters);
    }
}
