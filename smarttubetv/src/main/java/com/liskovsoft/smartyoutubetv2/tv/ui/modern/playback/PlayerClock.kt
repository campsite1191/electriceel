package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The clock and the time the video ends at, in the top end corner of the player overlay: 24-hour, minutes only.
 */
@Composable
fun PlayerClock(state: PlayerState, modifier: Modifier = Modifier) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Minutes only: wake at the next minute instead of ticking every second
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMs = now
            delay(60_000 - now % 60_000)
        }
    }

    val endMs = nowMs + (state.remainingMs / state.speed.coerceAtLeast(0.1f)).toLong()

    Column(modifier = modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.End) {
        BasicText(formatTime(nowMs), style = TextStyle(color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium))
        BasicText(formatTime(endMs), style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp))
    }
}

private fun formatTime(timeMs: Long): String =
    TIME_FORMAT.format(Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()))
