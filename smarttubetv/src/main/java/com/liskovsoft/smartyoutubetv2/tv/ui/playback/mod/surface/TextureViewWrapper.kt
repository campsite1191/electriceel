package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface

import android.content.Context
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import com.liskovsoft.smartyoutubetv2.tv.R

class TextureViewWrapper(context: Context, root: ViewGroup) : SurfaceWrapper {
    private val videoSurface: TextureView = LayoutInflater.from(context).inflate(
        R.layout.lb_video_texture, root, false
    ) as TextureView

    override fun getSurfaceView(): View {
        return videoSurface
    }
}
