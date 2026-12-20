package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface

import android.view.View
import androidx.leanback.app.PlaybackSupportFragmentGlueHost
import androidx.leanback.media.PlaybackGlueHost

/**
 * [PlaybackGlueHost] of the [SurfacePlaybackFragment]: the player shows the video on the
 * fragment's surface, and HDR formats may switch it to the direct SurfaceView path.
 */
class SurfacePlaybackFragmentGlueHost(
    @Suppress("HidingField") // Supertype field is package scope to avoid synthetic accessor
    private val fragment: SurfacePlaybackFragment
) : PlaybackSupportFragmentGlueHost(fragment) {
    /**
     * The view the video is shown on, live (the surface view may be replaced, e.g. for a texture view).
     */
    fun getSurfaceView(): View? {
        return fragment.getSurfaceView()
    }

    /**
     * HDR and Dolby Vision formats play on the direct SurfaceView path (see SurfacePlaybackFragment#setHdrPlayback).
     */
    fun setHdrPlayback(hdr: Boolean) {
        fragment.setHdrPlayback(hdr)
    }
}
