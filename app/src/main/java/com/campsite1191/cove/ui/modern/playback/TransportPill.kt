package com.campsite1191.cove.ui.modern.playback

import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import coil3.compose.rememberAsyncImagePainter
import com.campsite1191.cove.playback.ui.actions.PlaybackAction

/**
 * One action pill of the modern player controls: the app-owned [PlaybackAction] and what it shows
 * at this snapshot. [ModernVideoPlayerGlue] republishes the list when an action changes.
 */
class TransportPill(
    val action: PlaybackAction,
    val label: CharSequence?,
    val contentDescription: CharSequence?,
    val icon: Drawable?,
    val group: Int
) {
    val actionId: Int
        get() = action.id
}

@Composable
internal fun rememberDrawablePainter(drawable: Drawable?): Painter? = drawable?.let { rememberAsyncImagePainter(it) }
