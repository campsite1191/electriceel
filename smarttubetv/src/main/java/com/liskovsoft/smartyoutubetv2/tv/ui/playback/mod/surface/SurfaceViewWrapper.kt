package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface

import android.content.Context
import android.view.LayoutInflater
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup

class SurfaceViewWrapper(context: Context, root: ViewGroup) : SurfaceWrapper {
    private val videoSurface: SurfaceView = LayoutInflater.from(context).inflate(
        androidx.leanback.R.layout.lb_video_surface, root, false
    ) as SurfaceView

    override fun getSurfaceView(): View {
        return videoSurface
    }
}
