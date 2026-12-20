package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface

import android.view.View

interface SurfaceWrapper {
    /**
     * The view the video is shown on. The player takes it as its surface (see PlaybackFragment#createPlayer).
     */
    fun getSurfaceView(): View
}
