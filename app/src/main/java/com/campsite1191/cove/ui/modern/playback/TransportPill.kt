package com.campsite1191.cove.ui.modern.playback

import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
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
    val group: Int,
) {
    val actionId: Int
        get() = action.id
}

/** Draws a platform [Drawable] in Compose: the action icons are platform drawables. */
internal class DrawablePainter(private val drawable: Drawable) : Painter() {
    override val intrinsicSize: Size
        get() = Size(
            drawable.intrinsicWidth.coerceAtLeast(1).toFloat(),
            drawable.intrinsicHeight.coerceAtLeast(1).toFloat(),
        )

    override fun DrawScope.onDraw() {
        drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
        drawable.draw(drawContext.canvas.nativeCanvas)
    }
}

@Composable
internal fun rememberDrawablePainter(drawable: Drawable?): Painter? =
    remember(drawable) { drawable?.let { DrawablePainter(it) } }
