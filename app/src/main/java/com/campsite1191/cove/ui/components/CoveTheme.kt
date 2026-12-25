package com.campsite1191.cove.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor as TvLocalContentColor
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Typography as TvTypography

/**
 * The typography of the Cove Compose UI for TV Material 3 components, aligned with the
 * Google Sans Flex variable scale of [CoveExpressiveTheme].
 */
val CoveTypography = TvTypography(
    displayMedium = TextStyle(fontFamily = DisplayFlexFont, fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFlexFont, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = TitleFlexFont, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = TitleFlexFont, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = TitleFlexFont, fontSize = 15.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = BodyFlexFont, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = BodyFlexFont, fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = BodyFlexFont, fontSize = 13.5.sp, lineHeight = 18.5.sp),
    labelLarge = TextStyle(fontFamily = BodyFlexFont, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = BodyFlexFont, fontSize = 13.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(fontFamily = BodyFlexFont, fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
)

/**
 * The Material theme of every Cove Compose screen: Material 3 Expressive for Material 3
 * components, with the TV Material theme and tonal color scheme kept for TV components.
 */
@Composable
fun CoveTheme(content: @Composable () -> Unit) {
    val palette = rememberPalette()
    val tvColors = remember(palette) { palette.toTvColorScheme() }

    CoveExpressiveTheme {
        TvMaterialTheme(
            colorScheme = tvColors,
            typography = CoveTypography
        ) {
            CompositionLocalProvider(
                TvLocalContentColor provides tvColors.onSurface,
                content = content
            )
        }
    }
}
