package com.campsite1191.cove.ui.playback.mod.surface

import android.content.Context
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import com.campsite1191.cove.R

class TextureViewWrapper(context: Context, root: ViewGroup) : SurfaceWrapper {
    private val videoSurface: TextureView = LayoutInflater.from(context).inflate(
        R.layout.lb_video_texture, root, false
    ) as TextureView

    override fun getSurfaceView(): View {
        return videoSurface
    }
}
