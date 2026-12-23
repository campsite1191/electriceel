package com.campsite1191.cove.ui.modern.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.ui.modern.common.ColorScheme

/**
 * Modern skin colors resolved from the activity theme, as Compose [Color]s.
 */
data class Palette(
    val primary: Color,
    val secondary: Color,
    val headerUnfocused: Color,
    val inactive: Color,
    val focusedPill: Color,
    val onFocusedPill: Color,
    val surface10: Color,
    val surface20: Color,
    val surface30: Color,
    val accent: Color,
    val onAccent: Color,
    val focusRing: Color,
    val brand: Color,
    val background: Color,
    val liveBadge: Color,
    val durationBadge: Color,
    val thumbPlaceholder: Color
)

@Composable
fun rememberPalette(): Palette {
    val context = LocalContext.current

    return remember(context) {
        Palette(
            primary = Color(ColorScheme.textPrimary(context)),
            secondary = Color(ColorScheme.textSecondary(context)),
            headerUnfocused = Color(ColorScheme.textHeaderUnfocused(context)),
            inactive = Color(ColorScheme.iconInactive(context)),
            focusedPill = Color(ColorScheme.focusedPill(context)),
            onFocusedPill = Color(ColorScheme.onFocusedPill(context)),
            surface10 = Color(ColorScheme.surface10(context)),
            surface20 = Color(ColorScheme.surface20(context)),
            surface30 = Color(ColorScheme.surface30(context)),
            accent = Color(ColorScheme.accent(context)),
            onAccent = Color(ColorScheme.onAccent(context)),
            focusRing = Color(ColorScheme.focusRing(context)),
            brand = Color(ColorScheme.brand(context)),
            background = Color(ColorScheme.background(context)),
            liveBadge = Color(ContextCompat.getColor(context, CommonR.color.dark_red)),
            durationBadge = Color(ContextCompat.getColor(context, R.color.duration_bg)),
            thumbPlaceholder = Color(ContextCompat.getColor(context, R.color.surface_thumb_placeholder))
        )
    }
}
