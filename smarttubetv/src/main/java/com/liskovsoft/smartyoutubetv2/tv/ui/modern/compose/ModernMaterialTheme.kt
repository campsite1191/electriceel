package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography

/**
 * The typography of the modern Compose UI: the Android TV type scale (androidx.tv.material3.Typography,
 * Roboto). Roles keep the library's values unless the modern skin's View styles or 10-ft legibility
 * need another size; each override says why.
 */
val ModernTypography = Typography(
    // The player's title and the sign-in code: 24sp as the scale, medium as Modern.Player.Title
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium),
    // The shelf headers, the search pill and the background video title: modern_shelf_header_size /
    // modern_search_field_text are 18sp, and the shelf header keeps the XML shelf's 24dp line
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    // A card's title (one or several lines) and a channel tab's: modern_tile_title_size is 16sp,
    // with the 22dp line of modern_tile_title_line_height that fits the fixed card text area
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    // The sign-in screen's text, and chat: modern_signin_text_size is 15sp
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 20.sp),
    // A card's metadata line: 14sp for 10-ft legibility, 19sp to fit the fixed card text area
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 19.sp),
    // A rail entry's label and a sign-in action's text: modern_rail_label_size is 15sp medium
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    // A small bold label over a thumbnail (badges, pills): 14sp bold for 10-ft legibility
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
    // The transport time line and a metadata label (the channel chip): 14sp for 10-ft legibility
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
)

/**
 * The Material theme of every modern Compose screen: this skin's typography, and its content color
 * (the palette's primary, see rememberModernPalette), so Text draws in the text color of the skin
 * unless a view sets its own (a focused pill, secondary text).
 */
@Composable
fun ModernMaterialTheme(content: @Composable () -> Unit) {
    val palette = rememberModernPalette()

    MaterialTheme(
        typography = ModernTypography,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides palette.primary,
            content = content,
        )
    }
}
