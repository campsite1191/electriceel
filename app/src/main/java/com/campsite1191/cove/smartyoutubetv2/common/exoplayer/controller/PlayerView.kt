package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.controller

import android.view.View
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem

interface PlayerView {
    fun setQualityInfo(info: String?)
    fun setVideo(video: Video?)

    /**
     * Position of the frame shown by frame stepping, ahead of the player's own position, or -1 when there's none
     */
    fun setFramePositionMs(positionMs: Long)

    /**
     * The view the video is shown on, for the frame rate hint told to its surface (see ExoPlayerController#sendFrameRateHint),
     * null when this view has none to tell.
     */
    fun getVideoSurfaceView(): View? = null

    /**
     * The selected video format changed: lets the view keep HDR and Dolby Vision formats on the direct SurfaceView path, which
     * passes them to the display as they are (a TextureView draws them through a GPU copy).
     */
    fun onVideoFormatChanged(format: FormatItem?) {
        // NOP
    }
}
