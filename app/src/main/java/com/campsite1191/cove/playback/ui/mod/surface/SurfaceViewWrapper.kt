package com.campsite1191.cove.playback.ui.mod.surface

import android.content.Context
import android.view.LayoutInflater
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import com.campsite1191.cove.R

class SurfaceViewWrapper(context: Context, root: ViewGroup) : SurfaceWrapper {
    private val videoSurface: SurfaceView = LayoutInflater.from(context).inflate(
        R.layout.video_surface,
        root,
        false
    ) as SurfaceView

    override val surfaceView: View get() = videoSurface
}
