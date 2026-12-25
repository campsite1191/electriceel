package com.campsite1191.cove.playback.ui.mod.surface

import android.content.Context
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import com.campsite1191.cove.R

class TextureViewWrapper(context: Context, root: ViewGroup) : SurfaceWrapper {
    private val videoSurface: TextureView = TextureView(context).apply {
        id = R.id.video_surface
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    override val surfaceView: View get() = videoSurface
}
