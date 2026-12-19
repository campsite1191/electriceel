package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Design tokens of the modern Compose UI: the shared scale of the shell.
 *
 * Component geometry that only one view uses stays next to it. Colors have their own home
 * ([ModernPalette]), motion its own ([com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme]).
 */
object ModernTokens {
    /** Icon sizes: the inline glyph and the rail avatar. */
    object Icon {
        val inline = 18.dp
        val avatar = 36.dp
    }

    /** The round and pill controls of the top bar. */
    object Control {
        val height = 36.dp
        val radius = 18.dp
        val maxWidth = 315.dp
        val padding = 16.dp
        val gap = 9.dp

        /** Keeps a pill's text off its rounded edges when a large font scale grows it. */
        val textInset = 4.dp

        /** Between an icon and its label inside a pill. */
        val iconGap = 8.dp
    }

    /** Text styles of the shell, one per role. */
    object Type {
        /** The one family of the modern skin: every style extends it. */
        private val base = TextStyle(fontFamily = FontFamily.SansSerif)

        /** Search text and the background video title. */
        val pill = base.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)

        /** A shelf's title. */
        val shelfTitle = base.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium)

        /** A rail entry's label. */
        val railEntry = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium)

        /** A card's title, one line. */
        val cardTitle = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium)

        /** A card's title, lines of a fixed height. */
        val cardTitleLines = cardTitle.copy(lineHeight = 22.sp)

        /** A card's metadata line. */
        val cardMeta = base.copy(fontSize = 13.sp, lineHeight = 17.sp)

        /** A small bold label over a thumbnail (badges, pills). */
        val badge = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold)

        /** A metadata label (the channel chip). */
        val metaLabel = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }

    /** The navigation rail. */
    object Rail {
        val width = 255.dp
        val itemHeight = 39.dp
        val itemRadius = 9.dp
        val itemStart = 16.5.dp
        val iconStart = 13.5.dp
        val labelStart = 45.dp
        val labelEnd = 13.5.dp
        val avatarStart = 4.5.dp
        val avatarTop = 31.5.dp
        val avatarWidth = 222.dp
        val listTop = 78.dp
        val listCollapsedExtra = 19.5.dp
        val border = 1.dp

        /** The content slides this far toward the end while the rail is expanded. */
        val expandShift = 189.dp
    }

    /** The top bar over the content. */
    object TopBar {
        val top = 33.dp
        val start = 78.dp
        val end = 42.dp
        val itemGap = 12.dp
        val logoHeight = 43.dp

        /** Where the content starts, below the bar. */
        val contentTop = 81.dp
    }
}
