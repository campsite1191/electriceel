package com.campsite1191.cove.playback.ui.mod.surface

import android.view.View
import com.campsite1191.cove.playback.ui.glue.PlaybackGlueHost
import com.campsite1191.cove.playback.ui.host.PlaybackHostGlueHost

/**
 * [PlaybackGlueHost] of the [SurfacePlaybackFragment]: the player shows the video on the
 * fragment's surface, and HDR formats may switch it to the direct SurfaceView path.
 */
class SurfacePlaybackFragmentGlueHost(
    private val surfaceFragment: SurfacePlaybackFragment
) : PlaybackHostGlueHost(surfaceFragment) {
    /**
     * The view the video is shown on, live (the surface view may be replaced, e.g. for a texture view).
     */
    val surfaceView: View? get() = surfaceFragment.surfaceView

    /**
     * HDR and Dolby Vision formats play on the direct SurfaceView path (see SurfacePlaybackFragment#setHdrPlayback).
     */
    fun updateHdrPlayback(hdr: Boolean) {
        surfaceFragment.updateHdrPlayback(hdr)
    }
}
