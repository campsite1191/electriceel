package com.campsite1191.cove.playback.ui.mod

import android.content.Context
import com.campsite1191.cove.playback.ui.mod.surface.SurfacePlaybackHost

/**
 * Disables this behavior when seeking: <em>Show or hide other rows other than PlaybackRow.</em>
 */
open class SeekModePlaybackHost(context: Context) : SurfacePlaybackHost(context) {
    private var inSeek = false

    /**
     * NOTE: MOD version. Removed part: hiding rows.<br/>
     * Show or hide other rows other than PlaybackRow.
     * @param inSeek True to make other rows visible, false to make other rows invisible.
     */
    override fun updateSeekMode(inSeek: Boolean) {
        if (this.inSeek == inSeek) {
            return
        }
        this.inSeek = inSeek
        if (this.inSeek) {
            stopFadeTimer()
            // Show UI while seeking with FastForward/Rewind keys
            showControlsOverlay(false)
        }
    }
}
