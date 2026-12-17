package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video

/**
 * Splits a card subtitle ("label • author • views • age") into the tile lines:
 * line 1 = author, line 2 = remaining info, label = leading quality/status mark.
 */
class CardMetadata(
    @JvmField val label: String?,
    @JvmField val line1: String?,
    @JvmField val line2: String?,
) {
    companion object {
        private const val DELIM = Video.TERTIARY_TEXT_DELIM

        @JvmStatic
        fun parse(secondTitle: CharSequence?): CardMetadata {
            if (secondTitle.isNullOrEmpty()) {
                return CardMetadata(null, null, null)
            }

            val parts = secondTitle.toString()
                .split(DELIM)
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "LIVE" }
                .toMutableList()

            if (parts.isEmpty()) {
                return CardMetadata(null, null, null)
            }

            val label = if (parts.size >= 4) parts.removeAt(0) else null

            if (parts[0][0].isDigit()) {
                return CardMetadata(label, null, join(parts, 0))
            }

            return CardMetadata(
                label,
                parts[0],
                if (parts.size > 1) join(parts, 1) else null,
            )
        }

        private fun join(parts: List<String>, from: Int): String {
            return parts.subList(from, parts.size).joinToString(" $DELIM ")
        }
    }
}
