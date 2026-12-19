package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import com.liskovsoft.smartyoutubetv2.common.R as CommonR

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

/**
 * Modern skin colors resolved from the activity theme, as Compose [Color]s.
 */
data class ModernPalette(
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
    val focusRing: Color,
    val brand: Color,
    val background: Color,
    val borderSubtle: Color,
    val liveBadge: Color,
    val durationBadge: Color,
    val thumbPlaceholder: Color,
    val isLight: Boolean,
)

@Composable
fun rememberModernPalette(): ModernPalette {
    val context = LocalContext.current

    return remember(context) {
        ModernPalette(
            primary = Color(ModernColorScheme.textPrimary(context)),
            secondary = Color(ModernColorScheme.textSecondary(context)),
            headerUnfocused = Color(ModernColorScheme.textHeaderUnfocused(context)),
            inactive = Color(ModernColorScheme.iconInactive(context)),
            focusedPill = Color(ModernColorScheme.focusedPill(context)),
            onFocusedPill = Color(ModernColorScheme.onFocusedPill(context)),
            surface10 = Color(ModernColorScheme.surface10(context)),
            surface20 = Color(ModernColorScheme.surface20(context)),
            surface30 = Color(ModernColorScheme.surface30(context)),
            accent = Color(ModernColorScheme.accent(context)),
            focusRing = Color(ModernColorScheme.focusRing(context)),
            brand = Color(ModernColorScheme.brand(context)),
            background = Color(ModernColorScheme.background(context)),
            borderSubtle = Color(ModernColorScheme.borderSubtle(context)),
            liveBadge = Color(ContextCompat.getColor(context, CommonR.color.dark_red)),
            durationBadge = Color(ContextCompat.getColor(context, R.color.modern_duration_bg)),
            thumbPlaceholder = Color(ContextCompat.getColor(context, R.color.modern_surface_thumb_placeholder)),
            isLight = ModernColorScheme.isLight(context),
        )
    }
}
