@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.ui.text.ExperimentalTextApi::class
)

package com.campsite1191.cove.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campsite1191.cove.R

internal val LocalIsOledScheme = compositionLocalOf { false }
internal val LocalAmbientGlowColor = compositionLocalOf { Color.Transparent }

private fun flexFamily(rond: Float, wdth: Float, opsz: Float): FontFamily = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.width(wdth),
            FontVariation.Setting("ROND", rond),
            FontVariation.Setting("opsz", opsz)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.width(wdth),
            FontVariation.Setting("ROND", rond),
            FontVariation.Setting("opsz", opsz)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.width(wdth),
            FontVariation.Setting("ROND", rond),
            FontVariation.Setting("opsz", opsz)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(wdth),
            FontVariation.Setting("ROND", rond),
            FontVariation.Setting("opsz", opsz)
        )
    )
)

internal val DisplayFlexFont = flexFamily(rond = 70f, wdth = 104f, opsz = 36f)
internal val TitleFlexFont = flexFamily(rond = 50f, wdth = 100f, opsz = 22f)
internal val BodyFlexFont = flexFamily(rond = 25f, wdth = 100f, opsz = 14f)

/** Applies OpenType tabular numerals (`tnum`) so ticking clocks and timers never jitter. */
internal fun TextStyle.tabularNumerals(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Material 3 Expressive theme of the Cove Compose UI: tonal palette, expressive motion scheme,
 * expanded shape scale, and Google Sans Flex variable typography at 10-foot TV scale.
 */
@Composable
fun CoveExpressiveTheme(content: @Composable () -> Unit) {
    val palette = rememberPalette()
    val isOled = remember(palette) { palette.background == Color.Black }
    val colorScheme = remember(palette) { palette.toExpressiveColorScheme() }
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
            LocalIsOledScheme provides isOled,
            content = content
        )
    }
}

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp),
    largeIncreased = RoundedCornerShape(22.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

private fun expressiveStyle(
    fontFamily: FontFamily,
    sizeSp: Float,
    lineHeightSp: Float,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: TextUnit = TextUnit.Unspecified
): TextStyle = TextStyle(
    fontFamily = fontFamily,
    fontSize = sizeSp.sp,
    lineHeight = lineHeightSp.sp,
    fontWeight = weight,
    letterSpacing = letterSpacing
)

/**
 * Material 3 Expressive type roles at the Cove TV scale using Google Sans Flex variable axes.
 */
private val CoveExpressiveTypography = Typography().copy(
    displayMedium = expressiveStyle(DisplayFlexFont, 40f, 48f, FontWeight.Bold, (-0.5).sp),
    displaySmall = expressiveStyle(DisplayFlexFont, 32f, 40f, FontWeight.Medium, (-0.25).sp),
    displaySmallEmphasized = expressiveStyle(DisplayFlexFont, 32f, 40f, FontWeight.Bold, (-0.4).sp),
    headlineMedium = expressiveStyle(DisplayFlexFont, 28f, 36f, FontWeight.SemiBold, (-0.25).sp),
    headlineMediumEmphasized = expressiveStyle(DisplayFlexFont, 28f, 36f, FontWeight.Bold, (-0.3).sp),
    headlineSmall = expressiveStyle(DisplayFlexFont, 24f, 32f, FontWeight.SemiBold, (-0.2).sp),
    headlineSmallEmphasized = expressiveStyle(DisplayFlexFont, 24f, 32f, FontWeight.Bold, (-0.25).sp),
    titleLarge = expressiveStyle(TitleFlexFont, 20f, 26f, FontWeight.Medium, (-0.1).sp),
    titleLargeEmphasized = expressiveStyle(TitleFlexFont, 22f, 28f, FontWeight.SemiBold, (-0.15).sp),
    titleMedium = expressiveStyle(TitleFlexFont, 17f, 23f, FontWeight.Medium),
    titleMediumEmphasized = expressiveStyle(TitleFlexFont, 17f, 23f, FontWeight.SemiBold),
    titleSmall = expressiveStyle(TitleFlexFont, 15.5f, 21f, FontWeight.Medium),
    titleSmallEmphasized = expressiveStyle(TitleFlexFont, 15.5f, 21f, FontWeight.SemiBold),
    bodyLarge = expressiveStyle(BodyFlexFont, 16f, 22f),
    bodyMedium = expressiveStyle(BodyFlexFont, 15f, 21f),
    bodyMediumEmphasized = expressiveStyle(BodyFlexFont, 15f, 21f, FontWeight.Medium),
    bodySmall = expressiveStyle(BodyFlexFont, 13.5f, 18.5f),
    bodySmallEmphasized = expressiveStyle(BodyFlexFont, 13.5f, 18.5f, FontWeight.Medium),
    labelLarge = expressiveStyle(BodyFlexFont, 15f, 20f, FontWeight.Medium),
    labelLargeEmphasized = expressiveStyle(BodyFlexFont, 15f, 20f, FontWeight.SemiBold),
    labelMedium = expressiveStyle(BodyFlexFont, 13.5f, 16f, FontWeight.SemiBold),
    labelMediumEmphasized = expressiveStyle(BodyFlexFont, 13.5f, 16f, FontWeight.Bold),
    labelSmall = expressiveStyle(BodyFlexFont, 13.5f, 18f, FontWeight.Medium),
    labelSmallEmphasized = expressiveStyle(BodyFlexFont, 13.5f, 18f, FontWeight.SemiBold)
)
