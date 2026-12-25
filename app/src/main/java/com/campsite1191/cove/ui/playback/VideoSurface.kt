package com.campsite1191.cove.ui.playback

import android.content.Context
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW

/**
 * The video surface of the Cove player, for [VideoSurface]: the player it shows (null
 * while none is made) and the surface type it renders it on.
 */
class VideoSurfaceState {
    var player by mutableStateOf<Player?>(null)

    /**
     * SurfaceView on the direct path (HDR/Dolby Vision), TextureView when the video is rotated,
     * flipped or the texture view setting asks for it.
     */
    var surfaceType by mutableIntStateOf(SURFACE_TYPE_SURFACE_VIEW)

    /**
     * Reports the underlying [SurfaceView] or [TextureView] so [Surface.setFrameRate] AFR hints
     * target the real video surface rather than a ComposeView wrapper.
     */
    var onSurfaceViewChanged: (View?) -> Unit = {}
}

/** The Compose host of [VideoSurface] for the Cove player. */
fun createVideoSurface(context: Context, state: VideoSurfaceState): ComposeView = ComposeView(context).apply {
    setContent { VideoSurface(state) }
}

/**
 * Hosts a [SurfaceView] or [TextureView] directly in Compose and binds it to [Player],
 * preserving direct [Surface] access for Android TV Auto Frame Rate hints.
 */
@Composable
fun VideoSurface(
    state: VideoSurfaceState,
    modifier: Modifier = Modifier
) {
    val player = state.player ?: return
    val useTexture = state.surfaceType == SURFACE_TYPE_TEXTURE_VIEW

    androidx.compose.runtime.key(useTexture) {
        AndroidView(
            factory = { ctx ->
                if (useTexture) {
                    TextureView(ctx).also { tv ->
                        player.setVideoTextureView(tv)
                        state.onSurfaceViewChanged(tv)
                    }
                } else {
                    SurfaceView(ctx).also { sv ->
                        player.setVideoSurfaceView(sv)
                        state.onSurfaceViewChanged(sv)
                    }
                }
            },
            update = { view ->
                if (view is TextureView) {
                    player.setVideoTextureView(view)
                } else if (view is SurfaceView) {
                    player.setVideoSurfaceView(view)
                }
                state.onSurfaceViewChanged(view)
            },
            onRelease = { view ->
                if (view is TextureView) {
                    player.clearVideoTextureView(view)
                } else if (view is SurfaceView) {
                    player.clearVideoSurfaceView(view)
                }
                state.onSurfaceViewChanged(null)
            },
            modifier = modifier.fillMaxSize()
        )
    }
}
