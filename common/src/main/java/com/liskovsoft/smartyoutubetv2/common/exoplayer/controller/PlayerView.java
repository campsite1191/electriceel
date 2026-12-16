package com.liskovsoft.smartyoutubetv2.common.exoplayer.controller;

import android.view.View;

import androidx.annotation.Nullable;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

public interface PlayerView {
    void setQualityInfo(String info);
    void setVideo(Video video);
    /**
     * Position of the frame shown by frame stepping, ahead of the player's own position, or -1 when there's none
     */
    void setFramePositionMs(long positionMs);

    /**
     * The view the video is shown on, for the frame rate hint told to its surface (see ExoPlayerController#sendFrameRateHint),
     * null when this view has none to tell.
     */
    @Nullable
    default View getVideoSurfaceView() {
        return null;
    }
}
