package com.campsite1191.cove.ui.playback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.playback.exoplayer.other.PlaybackStatsSnapshot
import com.campsite1191.cove.ui.components.tabularNumerals

/**
 * Compact, non-focusable "Stats for Nerds" HUD powered by [Media3StatsCollector].
 */
@Composable
fun PlaybackStatsHud(
    stats: PlaybackStatsSnapshot,
    modifier: Modifier = Modifier
) {
    if (!stats.visible) return

    val style = MaterialTheme.typography.labelSmall.tabularNumerals()
    val textColor = Color.White.copy(alpha = 0.92f)

    Surface(
        modifier = modifier.widthIn(max = 520.dp),
        shape = MaterialTheme.shapes.medium,
        color = Color.Black.copy(alpha = 0.72f),
        contentColor = textColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (stats.videoSummary.isNotEmpty()) Text(stats.videoSummary, style = style, maxLines = 1)
            if (stats.decoderSummary.isNotEmpty()) Text(stats.decoderSummary, style = style, maxLines = 1)
            if (stats.audioSummary.isNotEmpty()) Text(stats.audioSummary, style = style, maxLines = 1)
            if (stats.displaySummary.isNotEmpty()) Text(stats.displaySummary, style = style, maxLines = 1)
            if (stats.networkSummary.isNotEmpty()) Text(stats.networkSummary, style = style, maxLines = 1)
            if (stats.bufferSummary.isNotEmpty()) Text(stats.bufferSummary, style = style, maxLines = 1)
        }
    }
}
