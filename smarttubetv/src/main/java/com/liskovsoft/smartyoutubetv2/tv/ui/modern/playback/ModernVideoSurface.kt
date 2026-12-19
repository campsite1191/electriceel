package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.media3.common.Player
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW

/**
 * The video surface of the modern player, for [ModernPlayerSurface]: the player it shows (null
 * while none is made) and the surface type it renders it on.
 */
class ModernVideoSurfaceState {
    var player by mutableStateOf<Player?>(null)

    /**
     * SurfaceView on the direct path (HDR/Dolby Vision), TextureView when the video is rotated,
     * flipped or the texture view setting asks for it (see SurfacePlaybackFragment).
     */
    var surfaceType by mutableIntStateOf(SURFACE_TYPE_SURFACE_VIEW)
}

/** The Compose host of [PlayerSurface] for the modern player. */
fun createModernVideoSurface(context: Context, state: ModernVideoSurfaceState): ComposeView =
    ComposeView(context).apply {
        setContent { ModernPlayerSurface(state) }
    }

/**
 * media3's [PlayerSurface] over the whole area: it owns the SurfaceView/TextureView and attaches
 * it to the player, so the player is never bound to a view by hand.
 */
@Composable
fun ModernPlayerSurface(state: ModernVideoSurfaceState) {
    val player = state.player ?: return

    PlayerSurface(
        player = player,
        modifier = Modifier.fillMaxSize(),
        surfaceType = state.surfaceType,
    )
}
