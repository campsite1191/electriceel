package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography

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
 * The Material theme of every modern Compose screen: this skin's typography. Colors come
 * from [ModernPalette] (see rememberModernPalette), not from a Material color scheme.
 */
@Composable
fun ModernMaterialTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        typography = ModernTypography,
        content = content,
    )
}
