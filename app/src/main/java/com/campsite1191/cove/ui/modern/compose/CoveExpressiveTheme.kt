@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.modern.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Material 3 Expressive theme of the modern Compose UI: the app palette mapped to M3 color roles,
 * with the expressive motion scheme, expressive shape scale, and the TV-size expressive type scale.
 */
@Composable
fun CoveExpressiveTheme(content: @Composable () -> Unit) {
    val palette = rememberPalette()
    val colorScheme = remember(palette) { palette.expressiveColorScheme() }
    val shapes = remember { ExpressiveShapes }
    val typography = remember { CoveExpressiveTypography }
    val motionScheme = remember { MotionScheme.expressive() }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        shapes = shapes,
        typography = typography
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onSurface,
            content = content
        )
    }
}

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

private fun expressiveStyle(sizeSp: Int, lineHeightSp: Int, weight: FontWeight = FontWeight.Normal): TextStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = sizeSp.sp,
    lineHeight = lineHeightSp.sp,
    fontWeight = weight
)

/**
 * Material 3 Expressive type roles at the modern TV scale: the same sizes and line heights as the
 * TV theme so the 10-foot layouts stay aligned, plus the expressive emphasized roles.
 */
private val CoveExpressiveTypography = Typography().copy(
    headlineSmall = expressiveStyle(24, 32, FontWeight.Medium),
    headlineSmallEmphasized = expressiveStyle(24, 32, FontWeight.SemiBold),
    titleLarge = expressiveStyle(18, 24, FontWeight.Medium),
    titleLargeEmphasized = expressiveStyle(18, 24, FontWeight.SemiBold),
    titleSmall = expressiveStyle(16, 22, FontWeight.Medium),
    titleSmallEmphasized = expressiveStyle(16, 22, FontWeight.SemiBold),
    bodyMedium = expressiveStyle(15, 20),
    bodyMediumEmphasized = expressiveStyle(15, 20, FontWeight.Medium),
    bodySmall = expressiveStyle(14, 19),
    bodySmallEmphasized = expressiveStyle(14, 19, FontWeight.Medium),
    labelLarge = expressiveStyle(15, 20, FontWeight.Medium),
    labelLargeEmphasized = expressiveStyle(15, 20, FontWeight.SemiBold),
    labelMedium = expressiveStyle(14, 16, FontWeight.Bold),
    labelMediumEmphasized = expressiveStyle(14, 16, FontWeight.Bold),
    labelSmall = expressiveStyle(14, 18, FontWeight.Medium),
    labelSmallEmphasized = expressiveStyle(14, 18, FontWeight.SemiBold)
)

private fun Palette.expressiveColorScheme(): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = onAccent,
    primaryContainer = accent,
    onPrimaryContainer = onAccent,
    inversePrimary = accent,
    secondary = primary,
    onSecondary = background,
    secondaryContainer = brand,
    onSecondaryContainer = primary,
    tertiary = accent,
    onTertiary = onAccent,
    tertiaryContainer = brand,
    onTertiaryContainer = primary,
    background = background,
    onBackground = primary,
    surface = background,
    onSurface = primary,
    surfaceVariant = surface10,
    onSurfaceVariant = secondary,
    surfaceTint = accent,
    inverseSurface = focusedPill,
    inverseOnSurface = onFocusedPill,
    error = liveBadge,
    onError = focusedPill,
    errorContainer = liveBadge,
    onErrorContainer = focusedPill,
    outline = surface30,
    outlineVariant = surface20,
    scrim = background,
    surfaceBright = focusedPill,
    surfaceDim = background,
    surfaceContainer = surface10,
    surfaceContainerHigh = surface10,
    surfaceContainerHighest = surface20,
    surfaceContainerLow = background,
    surfaceContainerLowest = background
)
