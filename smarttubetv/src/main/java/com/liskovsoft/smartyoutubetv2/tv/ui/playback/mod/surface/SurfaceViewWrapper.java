package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

public class SurfaceViewWrapper implements SurfaceWrapper {
    private final SurfaceView mVideoSurface;

    public SurfaceViewWrapper(Context context, ViewGroup root) {
        mVideoSurface = (SurfaceView) LayoutInflater.from(context).inflate(
                androidx.leanback.R.layout.lb_video_surface, root, false);
    }

    @Override
    public View getSurfaceView() {
        return mVideoSurface;
    }
}
