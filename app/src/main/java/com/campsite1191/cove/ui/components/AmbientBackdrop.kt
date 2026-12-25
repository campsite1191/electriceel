@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.components

import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.delay

private const val AMBIENT_DWELL_MS = 180L
private const val AMBIENT_PEAK_ALPHA = 0.14f

/**
 * Draws a wide, dithered 4-stop top atmospheric wash behind browse content.
 *
 * Debounced by 180ms on focus dwell and animated with [MaterialTheme.motionScheme]'s
 * `slowEffectsSpec()` to prevent Mini-LED local-dimming zone pumping during rapid D-pad
 * scrolling. Disabled on OLED schemes so `#000000` stays pure black.
 */
internal fun Modifier.ambientBackdropGlow(targetColor: Color): Modifier = composed {
    if (LocalIsOledScheme.current || targetColor == Color.Transparent) {
        return@composed this
    }

    var settledColor by remember { mutableStateOf(Color.Transparent) }
    LaunchedEffect(targetColor) {
        delay(AMBIENT_DWELL_MS)
        settledColor = targetColor
    }

    val animatedColor by animateColorAsState(
        targetValue = settledColor,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "ambientBackdropGlow"
    )

    if (animatedColor.alpha <= 0.002f) {
        return@composed this
    }

    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
        }
    }

    drawBehind {
        val radius = (size.width * 0.85f).coerceAtLeast(1f)
        val cx = size.width * 0.48f
        val cy = -size.height * 0.10f
        val c0 = animatedColor.copy(alpha = AMBIENT_PEAK_ALPHA).toArgb()
        val c1 = animatedColor.copy(alpha = AMBIENT_PEAK_ALPHA * 0.57f).toArgb()
        val c2 = animatedColor.copy(alpha = AMBIENT_PEAK_ALPHA * 0.18f).toArgb()
        val c3 = android.graphics.Color.TRANSPARENT

        paint.shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(c0, c1, c2, c3),
            floatArrayOf(0f, 0.35f, 0.70f, 1.0f),
            Shader.TileMode.CLAMP
        )

        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}
