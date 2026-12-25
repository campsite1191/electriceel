package com.campsite1191.cove.ui.components

import androidx.compose.ui.unit.dp

/**
 * Design tokens of the Cove Compose UI: the shared scale of the shell.
 *
 * Component geometry that only one view uses stays next to it. Typography and colors belong
 * to the Material theme (see CoveTheme); motion belongs to Theme.
 */
internal object Tokens {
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

    /** The navigation rail. */
    object Rail {
        val width = 255.dp
        val itemHeight = 44.dp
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
        val bottomPadding = 28.dp

        /** The content slides this far toward the end while the rail is expanded. */
        val expandShift = 189.dp
    }

    /** The top bar over the content. */
    object TopBar {
        val top = 33.dp
        val start = 78.dp
        val end = 48.dp
        val itemGap = 12.dp
        val barHeight = 48.dp

        /** Where the content starts, below the bar. */
        val contentTop = 81.dp
    }
}
