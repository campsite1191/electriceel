package com.campsite1191.cove.playback.ui.mod.surface

import android.view.View

interface SurfaceWrapper {
    /**
     * The view the video is shown on. The player takes it as its surface (see PlaybackController#createPlayer).
     */
    fun getSurfaceView(): View
}
