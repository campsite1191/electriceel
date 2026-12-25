package com.campsite1191.cove.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.tv.material3.ColorScheme as TvColorScheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Generates an OLED-safe, Mini-LED–calibrated Material 3 Expressive [ColorScheme] and matching
 * TV [TvColorScheme] from the activity's resolved [Palette].
 *
 * - OLED schemes (`background == Color.Black`) keep `background`, `surface`, and
 *   `surfaceContainerLowest` at exact `Color.Black`, while stepping elevated containers cleanly
 *   above near-black crush (`>= 7%` sRGB).
 * - Regular dark schemes use a deep hue-tinted charcoal canvas with a 5-step tonal container
 *   ladder.
 * - `inverseSurface` is capped at soft theme-tinted ivory (~89% luma) to avoid 100% `#FFFFFF`
 *   Mini-LED local-dimming blooming while maintaining >11:1 AAA contrast.
 */
internal fun Palette.toExpressiveColorScheme(): ColorScheme {
    val tokens = computeTonalTokens(this)
    return darkColorScheme(
        primary = tokens.primary,
        onPrimary = tokens.onPrimary,
        primaryContainer = tokens.primaryContainer,
        onPrimaryContainer = tokens.onPrimaryContainer,
        inversePrimary = tokens.primary,
        secondary = tokens.secondary,
        onSecondary = tokens.onSecondary,
        secondaryContainer = tokens.secondaryContainer,
        onSecondaryContainer = tokens.onSecondaryContainer,
        tertiary = tokens.tertiary,
        onTertiary = tokens.onTertiary,
        tertiaryContainer = tokens.tertiaryContainer,
        onTertiaryContainer = tokens.onTertiaryContainer,
        background = tokens.background,
        onBackground = tokens.onSurface,
        surface = tokens.surface,
        onSurface = tokens.onSurface,
        surfaceVariant = tokens.surfaceContainerHigh,
        onSurfaceVariant = tokens.onSurfaceVariant,
        surfaceTint = tokens.primary,
        inverseSurface = tokens.inverseSurface,
        inverseOnSurface = tokens.inverseOnSurface,
        error = tokens.error,
        onError = tokens.onError,
        errorContainer = tokens.errorContainer,
        onErrorContainer = tokens.onErrorContainer,
        outline = tokens.outline,
        outlineVariant = tokens.outlineVariant,
        scrim = Color.Black,
        surfaceBright = tokens.surfaceContainerHighest,
        surfaceDim = tokens.surfaceContainerLowest,
        surfaceContainerLowest = tokens.surfaceContainerLowest,
        surfaceContainerLow = tokens.surfaceContainerLow,
        surfaceContainer = tokens.surfaceContainer,
        surfaceContainerHigh = tokens.surfaceContainerHigh,
        surfaceContainerHighest = tokens.surfaceContainerHighest
    )
}

internal fun Palette.toTvColorScheme(): TvColorScheme {
    val tokens = computeTonalTokens(this)
    return tvDarkColorScheme(
        primary = tokens.primary,
        onPrimary = tokens.onPrimary,
        primaryContainer = tokens.primaryContainer,
        onPrimaryContainer = tokens.onPrimaryContainer,
        inversePrimary = tokens.primary,
        secondary = tokens.secondary,
        onSecondary = tokens.onSecondary,
        secondaryContainer = tokens.secondaryContainer,
        onSecondaryContainer = tokens.onSecondaryContainer,
        tertiary = tokens.tertiary,
        onTertiary = tokens.onTertiary,
        tertiaryContainer = tokens.tertiaryContainer,
        onTertiaryContainer = tokens.onTertiaryContainer,
        background = tokens.background,
        onBackground = tokens.onSurface,
        surface = tokens.surface,
        onSurface = tokens.onSurface,
        surfaceVariant = tokens.surfaceContainerHigh,
        onSurfaceVariant = tokens.onSurfaceVariant,
        surfaceTint = tokens.primary,
        inverseSurface = tokens.inverseSurface,
        inverseOnSurface = tokens.inverseOnSurface,
        error = tokens.error,
        onError = tokens.onError,
        errorContainer = tokens.errorContainer,
        onErrorContainer = tokens.onErrorContainer,
        border = tokens.outline,
        borderVariant = tokens.outlineVariant,
        scrim = Color.Black
    )
}

private data class TonalTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color
)

private fun computeTonalTokens(palette: Palette): TonalTokens {
    val isOled = palette.background == Color.Black
    val accentHsl = palette.accent.toHsl()
    val brandHsl = palette.brand.toHsl()
    val isNeutral = accentHsl.s < 0.12f && brandHsl.s < 0.12f
    val seedHue = when {
        accentHsl.s >= 0.12f -> accentHsl.h
        brandHsl.s >= 0.12f -> brandHsl.h
        else -> 220f
    }
    val tintChroma = if (isNeutral) 0.04f else 0.12f

    val bg = if (isOled) Color.Black else lerp(palette.background, hslColor(seedHue, tintChroma, 0.08f), 0.25f)
    val surfaceLowest = if (isOled) Color.Black else hslColor(seedHue, tintChroma, 0.055f)
    val surfaceLow = hslColor(seedHue, tintChroma, if (isOled) 0.085f else 0.10f)
    val surfaceMid = hslColor(seedHue, tintChroma, if (isOled) 0.125f else 0.14f)
    val surfaceHigh = hslColor(seedHue, tintChroma, if (isOled) 0.175f else 0.19f)
    val surfaceHighest = hslColor(seedHue, tintChroma, if (isOled) 0.23f else 0.245f)

    val onSurface = Color(0xFFE8EBF0)
    val onSurfaceVariant = Color(0xFFB8BEC9)
    val inverseSurface = lerp(Color(0xFFE2E6EE), hslColor(seedHue, 0.25f, 0.90f), 0.08f)
    val inverseOnSurface = Color(0xFF0E1014)

    val primary = ensureContrast(palette.accent, bg, minRatio = 4.5f)
    val onPrimary = if (primary.luminance() > 0.184f) Color(0xFF0B0E14) else Color(0xFFF4F6FA)

    val primaryContainer = hslColor(
        h = seedHue,
        s = if (isNeutral) 0.10f else accentHsl.s.coerceIn(0.35f, 0.72f),
        l = 0.22f
    )
    val onPrimaryContainer = hslColor(
        h = seedHue,
        s = if (isNeutral) 0.08f else 0.35f,
        l = 0.92f
    )

    val secondary = hslColor(
        h = seedHue,
        s = if (isNeutral) 0.08f else 0.28f,
        l = 0.74f
    )
    val onSecondary = Color(0xFF0E1117)
    val secondaryContainer = hslColor(
        h = seedHue,
        s = if (isNeutral) 0.08f else 0.24f,
        l = 0.20f
    )
    val onSecondaryContainer = Color(0xFFE4E8F0)

    val tertiaryHue = if (isNeutral) 250f else (seedHue + 35f) % 360f
    val tertiary = hslColor(tertiaryHue, if (isNeutral) 0.22f else 0.55f, 0.74f)
    val onTertiary = Color(0xFF101218)
    val tertiaryContainer = hslColor(tertiaryHue, if (isNeutral) 0.18f else 0.42f, 0.22f)
    val onTertiaryContainer = hslColor(tertiaryHue, 0.35f, 0.92f)

    val error = Color(0xFFF24455)
    val onError = Color(0xFFFFF5F6)
    val errorContainer = Color(0xFF4A1219)
    val onErrorContainer = Color(0xFFFFDAD9)

    val outline = hslColor(seedHue, tintChroma, 0.38f)
    val outlineVariant = hslColor(seedHue, tintChroma, 0.26f)

    return TonalTokens(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = bg,
        surface = bg,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceContainerLowest = surfaceLowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceMid,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest
    )
}

private data class Hsl(val h: Float, val s: Float, val l: Float)

private fun Color.toHsl(): Hsl {
    val r = red
    val g = green
    val b = blue
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val l = (maxVal + minVal) / 2f
    val d = maxVal - minVal
    if (d == 0f) {
        return Hsl(0f, 0f, l)
    }
    val s = if (l > 0.5f) d / (2f - maxVal - minVal) else d / (maxVal + minVal)
    val h = when (maxVal) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return Hsl(h, s, l)
}

private fun hslColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f)
    )
}

private fun ensureContrast(fg: Color, bg: Color, minRatio: Float): Color {
    if (contrastRatio(fg, bg) >= minRatio) {
        return fg
    }
    val hsl = fg.toHsl()
    var low = hsl.l
    var high = 0.92f
    var best = fg
    repeat(10) {
        val mid = (low + high) / 2f
        val candidate = hslColor(hsl.h, hsl.s, mid)
        if (contrastRatio(candidate, bg) >= minRatio) {
            best = candidate
            high = mid
        } else {
            low = mid
        }
    }
    return best
}

internal fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
}
