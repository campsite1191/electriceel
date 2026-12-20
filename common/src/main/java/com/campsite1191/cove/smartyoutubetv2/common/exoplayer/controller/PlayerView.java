package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.controller;

import android.view.View;

import androidx.annotation.Nullable;

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem;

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

    /**
     * The selected video format changed: lets the view keep HDR and Dolby Vision formats on the direct SurfaceView path, which
     * passes them to the display as they are (a TextureView draws them through a GPU copy).
     */
    default void onVideoFormatChanged(@Nullable FormatItem format) {
        // NOP
    }
}
