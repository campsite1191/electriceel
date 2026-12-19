package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ColorScheme
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme

/**
 * The typography of the modern Compose UI: the skin's text scale as Material roles.
 *
 * One family for every style, as the View styles of the skin.
 */
val ModernTypography = Typography(
    // The sign-in screen's title
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 45.sp, fontWeight = FontWeight.Bold),
    // The sign-in screen's code
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 24.sp, fontWeight = FontWeight.Bold),
    // A shelf's title
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 18.sp, fontWeight = FontWeight.Medium),
    // Search text and the background video title
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 18.sp, fontWeight = FontWeight.Bold),
    // A card's title, one line
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, fontWeight = FontWeight.Medium),
    // A card's title, lines of a fixed height
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium,
    ),
    // The sign-in screen's text
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp),
    // A card's metadata line
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 19.sp),
    // A rail entry's label, and a sign-in action's text
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, fontWeight = FontWeight.Medium),
    // A small bold label over a thumbnail (badges, pills)
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, fontWeight = FontWeight.Bold),
    // A metadata label (the channel chip)
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, fontWeight = FontWeight.Medium),
)

/**
 * The Material color scheme of the modern skin, from its color scheme (see [ModernPalette]).
 *
 * The focused pill is the primary: it is what a focused control is painted with.
 */
fun modernColorScheme(palette: ModernPalette): ColorScheme {
    val primary = palette.focusedPill
    val onPrimary = palette.onFocusedPill

    return if (palette.isLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = palette.surface20,
            onPrimaryContainer = palette.primary,
            secondary = palette.secondary,
            onSecondary = palette.background,
            secondaryContainer = palette.surface10,
            onSecondaryContainer = palette.primary,
            tertiary = palette.accent,
            onTertiary = onPrimary,
            background = palette.background,
            onBackground = palette.primary,
            surface = palette.background,
            onSurface = palette.primary,
            surfaceVariant = palette.surface20,
            onSurfaceVariant = palette.secondary,
            border = palette.borderSubtle,
            borderVariant = palette.borderSubtle,
            error = palette.liveBadge,
            onError = Color.White,
            scrim = palette.durationBadge,
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = palette.surface20,
            onPrimaryContainer = palette.primary,
            secondary = palette.secondary,
            onSecondary = palette.background,
            secondaryContainer = palette.surface10,
            onSecondaryContainer = palette.primary,
            tertiary = palette.accent,
            onTertiary = onPrimary,
            background = palette.background,
            onBackground = palette.primary,
            surface = palette.background,
            onSurface = palette.primary,
            surfaceVariant = palette.surface20,
            onSurfaceVariant = palette.secondary,
            border = palette.borderSubtle,
            borderVariant = palette.borderSubtle,
            error = palette.liveBadge,
            onError = Color.White,
            scrim = palette.durationBadge,
        )
    }
}

/**
 * The Material theme of every modern Compose screen: this skin's typography and colors.
 */
@Composable
fun ModernMaterialTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = modernColorScheme(rememberModernPalette()),
        typography = ModernTypography,
        content = content,
    )
}
