package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface;

import android.view.View;
import androidx.leanback.app.PlaybackSupportFragmentGlueHost;
import androidx.leanback.media.PlaybackGlueHost;

/**
 * {@link PlaybackGlueHost} of the {@link SurfacePlaybackFragment}: the player shows the video on the
 * fragment's surface, and HDR formats may switch it to the direct SurfaceView path.
 */
public class SurfacePlaybackFragmentGlueHost extends PlaybackSupportFragmentGlueHost {
    @SuppressWarnings("HidingField") // Supertype field is package scope to avoid synthetic accessor
    private final SurfacePlaybackFragment mFragment;

    public SurfacePlaybackFragmentGlueHost(SurfacePlaybackFragment fragment) {
        super(fragment);
        this.mFragment = fragment;
    }

    /**
     * The view the video is shown on, live (the surface view may be replaced, e.g. for a texture view).
     */
    public View getSurfaceView() {
        return mFragment.getSurfaceView();
    }

    /**
     * HDR and Dolby Vision formats play on the direct SurfaceView path (see SurfacePlaybackFragment#setHdrPlayback).
     */
    public void setHdrPlayback(boolean hdr) {
        mFragment.setHdrPlayback(hdr);
    }

}
