package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.media3.common.Player
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.indicators.TimeText
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.liskovsoft.sharedutils.helpers.DateHelper
import com.liskovsoft.smartyoutubetv2.common.R as CommonR
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernMaterialTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernPalette
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.rememberModernPalette

/**
 * What the Compose transport row shows, fed by [ModernPlaybackFragment] and the player glue:
 * the player (null while none is made), the quality line and the seek bar segments.
 */
class ModernTransportState {
    var player by mutableStateOf<Player?>(null)
    var quality by mutableStateOf("")
    var segments by mutableStateOf<List<SeekBarSegment>>(emptyList())
    var focusRequest by mutableStateOf(TransportFocus.NONE)

    internal val playPauseRequester = FocusRequester()
    internal val seekRequester = FocusRequester()

    /** Asks the row to move its focus to play/pause on the next frame. */
    fun requestPlayPauseFocus() {
        focusRequest = TransportFocus.PLAY_PAUSE
    }

    /** Asks the row to move its focus to the seek bar on the next frame. */
    fun requestSeekFocus() {
        focusRequest = TransportFocus.SEEK
    }
}

/** Where the transport row should put the focus (see [ModernTransportState.focusRequest]). */
enum class TransportFocus { NONE, PLAY_PAUSE, SEEK }

/** What the transport row asks the player fragment to do. */
interface ModernTransportCallbacks {
    /** Play/pause was pressed (OK on the button or on the seek bar). */
    fun onPlayPauseClicked()

    /** The seek bar stepped by [deltaMs] (negative: backward). */
    fun onSeekBy(deltaMs: Long)

    /** Left/right left the row: move the focus to the pills, forward (right) or backward (left). */
    fun onFocusExit(forward: Boolean)

    /** Up from play/pause: move the focus to the seek bar. */
    fun onFocusSeek()

    /** Up from the seek bar: hide the overlay. */
    fun onTopEdgeFocused()
}

/** Sets the transport row content. For the Java side (ModernPlaybackFragment), which owns the player. */
fun ComposeView.setModernTransportContent(state: ModernTransportState, callbacks: ModernTransportCallbacks) {
    setContent {
        ModernMaterialTheme {
            ModernTransportRow(state, callbacks)
        }
    }
}

/**
 * The transport of the modern player in Compose: the time line (elapsed • remaining, quality •
 * duration), the seek bar with the buffered part and the chapter segments, and the centered
 * play/pause button with its label.
 */
@Composable
fun ModernTransportRow(state: ModernTransportState, callbacks: ModernTransportCallbacks) {
    val player = state.player ?: return

    LaunchedEffect(state.focusRequest) {
        when (state.focusRequest) {
            TransportFocus.PLAY_PAUSE -> state.playPauseRequester.requestFocus()
            TransportFocus.SEEK -> state.seekRequester.requestFocus()
            TransportFocus.NONE -> {}
        }
        state.focusRequest = TransportFocus.NONE
    }

    // Media3's own ticker: the position while playing, and the jumps of a seek
    TimeText(player, tickIntervalMs = TICK_MS) {
        val progress: ProgressStateWithTickInterval = this
        val palette = rememberModernPalette()
        val margin = dimensionResource(R.dimen.modern_player_margin)
        val context = LocalContext.current
        val playerData = remember(context) { PlayerData.instance(context) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = margin),
        ) {
            TimeLine(progress, state, playerData, palette)
            Spacer(Modifier.height(dimensionResource(R.dimen.modern_player_seek_top)))
            TransportSeekBar(progress, state, callbacks, palette)
            Spacer(Modifier.height(dimensionResource(R.dimen.modern_player_seek_bottom)))
            PlayPause(player, state, callbacks, palette)
        }
    }
}

/** Elapsed • remaining (or ending time) at the start, quality • duration at the end. */
@Composable
private fun TimeLine(
    progress: ProgressStateWithTickInterval,
    state: ModernTransportState,
    playerData: PlayerData,
    palette: ModernPalette,
) {
    val positionMs = progress.currentPositionMs.coerceAtLeast(0)
    val durationMs = progress.durationMs
    val speed = state.player?.playbackParameters?.speed ?: 1f
    val remainingMs = ((durationMs - positionMs) / speed).toLong().coerceAtLeast(0)
    val isLive = state.player?.isCurrentMediaItemLive == true
    val style = MaterialTheme.typography.labelSmall

    Row(Modifier.fillMaxWidth().height(dimensionResource(R.dimen.modern_player_time_height))) {
        Row {
            TimeLabel(formatTime(positionMs), style, palette)
            if (durationMs > 0 && !isLive) {
                Separator(style, palette)
                when {
                    playerData.isRemainingTimeEnabled() -> TimeLabel("- ${formatTime(remainingMs)}", style, palette)
                    playerData.isEndingTimeEnabled() -> TimeLabel(
                        stringResource(CommonR.string.player_ending_time, DateHelper.toShortTime(System.currentTimeMillis() + remainingMs)),
                        style, palette,
                    )
                }
            }
        }

        Spacer(Modifier.width(dimensionResource(R.dimen.modern_player_time_gap)))

        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            if (state.quality.isNotEmpty()) {
                Text(
                    text = state.quality,
                    style = style,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Separator(style, palette)
            }
            TimeLabel(if (isLive) stringResource(CommonR.string.badge_live) else formatTime(durationMs), style, palette)
        }
    }
}

@Composable
private fun TimeLabel(text: String, style: androidx.compose.ui.text.TextStyle, palette: ModernPalette) {
    Text(text = text, style = style, color = palette.primary, maxLines = 1)
}

/** The dot between two labels (as Modern.Player.Separator). */
@Composable
private fun Separator(style: androidx.compose.ui.text.TextStyle, palette: ModernPalette) {
    val gap = dimensionResource(R.dimen.modern_player_separator_gap)
    Text(
        text = stringResource(R.string.modern_player_separator),
        style = style,
        color = palette.secondary,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = gap),
    )
}

/**
 * The seek bar: track, buffered part, played part, chapter segments and the knob (always at its
 * active radius, focused or not). Left/right seek, down goes to play/pause, up hides the overlay.
 */
@Composable
private fun TransportSeekBar(
    progress: ProgressStateWithTickInterval,
    state: ModernTransportState,
    callbacks: ModernTransportCallbacks,
    palette: ModernPalette,
) {
    var focused by remember { mutableStateOf(false) }
    val accelerator = remember { SeekAccelerator() }
    val context = LocalContext.current
    val seekIntervalMs = remember(context) { PlayerData.instance(context).seekIncrementMs.toLong() }
    val durationMs = progress.durationMs
    val progressFraction = fraction(progress.currentPositionMs, durationMs)
    val bufferedFraction = fraction(progress.bufferedPositionMs, durationMs)
    val barHeight = dimensionResource(R.dimen.modern_player_bar_height)
    val activeBarHeight = dimensionResource(R.dimen.modern_player_bar_active_height)
    val knobRadius = dimensionResource(R.dimen.modern_player_knob_radius)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.modern_player_seek_height))
            .focusRequester(state.seekRequester)
            .focusable()
            .focusProperties { down = state.playPauseRequester }
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event: KeyEvent ->
                when (event.key) {
                    Key.DirectionLeft, Key.Minus, Key.MediaRewind -> onSeekKey(event, accelerator, seekIntervalMs, false, callbacks)
                    Key.DirectionRight, Key.Plus, Key.MediaFastForward -> onSeekKey(event, accelerator, seekIntervalMs, true, callbacks)
                    Key.DirectionUp -> {
                        if (event.type == KeyEventType.KeyDown) callbacks.onTopEdgeFocused()
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        // As the old progress bar's click: the press is the row's, the release toggles
                        if (event.type == KeyEventType.KeyUp) callbacks.onPlayPauseClicked()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val height = (if (focused) activeBarHeight else barHeight).toPx()
        val radius = knobRadius.toPx()
        val centerY = size.height / 2f
        val trackInset = height / 2f
        val trackWidth = size.width - trackInset * 2
        val progressWidth = size.width - radius * 2
        val corner = CornerRadius(height / 2f)

        drawRoundRect(
            color = palette.surface30,
            topLeft = Offset(trackInset, centerY - height / 2f),
            size = Size(trackWidth, height),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = palette.surface30,
            topLeft = Offset(trackInset, centerY - height / 2f),
            size = Size(trackWidth * bufferedFraction, height),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = palette.accent,
            topLeft = Offset(trackInset, centerY - height / 2f),
            size = Size(trackWidth * progressFraction, height),
            cornerRadius = corner,
        )

        for (segment in state.segments) {
            val start = segment.startProgress.coerceIn(0f, 1f)
            val end = segment.endProgress.coerceIn(start, 1f)
            var right = end * size.width
            val left = start * size.width
            // Bookmark segment (1px width) fix
            if (right - left < height / 2f) right = left + height / 2f
            drawRoundRect(
                color = Color(segment.color),
                topLeft = Offset(left, centerY - height / 2f),
                size = Size(right - left, height),
                cornerRadius = corner,
            )
        }

        drawCircle(
            color = palette.focusedPill,
            radius = radius,
            center = Offset(radius + progressWidth * progressFraction, centerY),
        )
    }
}

/** A seek key: steps on press and on the repeats of a held key (the longer it is held, the bigger). */
private fun onSeekKey(
    event: KeyEvent,
    accelerator: SeekAccelerator,
    intervalMs: Long,
    forward: Boolean,
    callbacks: ModernTransportCallbacks,
): Boolean {
    when (event.type) {
        KeyEventType.KeyDown -> callbacks.onSeekBy(
            (if (forward) 1 else -1) * accelerator.nextStepMs(intervalMs, event.nativeKeyEvent.repeatCount > 0),
        )
        KeyEventType.KeyUp -> accelerator.reset()
    }

    return true
}

/** The step of a seek made with the keys: the seek interval, growing only while a key is held. */
private class SeekAccelerator {
    private var stepMs = -1L
    private var lastIncreaseMs = 0L

    fun reset() {
        stepMs = -1
    }

    fun nextStepMs(intervalMs: Long, isKeyRepeat: Boolean): Long {
        val nowMs = SystemClock.uptimeMillis()

        if (!isKeyRepeat || stepMs == -1L) {
            stepMs = intervalMs
            lastIncreaseMs = nowMs
        } else if (nowMs - lastIncreaseMs >= SPEED_INCREASE_PERIOD_MS) {
            stepMs = (stepMs * SPEED_INCREASE_FACTOR).toLong().coerceAtMost(MAX_STEP_MS)
            lastIncreaseMs = nowMs
        }

        return stepMs
    }

    private companion object {
        private const val SPEED_INCREASE_PERIOD_MS = 1_000L
        private const val SPEED_INCREASE_FACTOR = 1.5
        private const val MAX_STEP_MS = 60_000L
    }
}

/**
 * Play/pause in its circle: white when focused, the surface tint otherwise. Left/right leaves the
 * row for the pills; up goes to the seek bar. The label under it shows with the focus.
 */
@Composable
private fun PlayPause(
    player: Player,
    state: ModernTransportState,
    callbacks: ModernTransportCallbacks,
    palette: ModernPalette,
) {
    val playPause = rememberPlayPauseButtonState(player)
    var focused by remember { mutableStateOf(false) }
    val size = dimensionResource(R.dimen.modern_player_play_button)
    val labelTop = dimensionResource(R.dimen.modern_player_label_top)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .focusRequester(state.playPauseRequester)
                .focusProperties { up = state.seekRequester }
                .onFocusChanged { focused = it.isFocused }
                .background(if (focused) palette.focusedPill else palette.surface10, CircleShape)
                // The release clicks (the press is the row's, see PlaybackTransportControlGlue#onKey)
                .clickable { callbacks.onPlayPauseClicked() }
                .onPreviewKeyEvent { event ->
                    val horizontal = event.key == Key.DirectionLeft || event.key == Key.DirectionRight
                    if (horizontal && event.type == KeyEventType.KeyDown) {
                        callbacks.onFocusExit(event.key == Key.DirectionRight)
                        true
                    } else if (event.key == Key.DirectionUp && event.type == KeyEventType.KeyDown) {
                        callbacks.onFocusSeek()
                        true
                    } else {
                        false
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (playPause.showPlay) R.drawable.modern_ic_play_arrow_filled else R.drawable.modern_ic_pause_filled,
                ),
                contentDescription = stringResource(
                    if (playPause.showPlay) {
                        androidx.leanback.R.string.lb_playback_controls_play
                    } else {
                        androidx.leanback.R.string.lb_playback_controls_pause
                    },
                ),
                tint = if (focused) palette.onFocusedPill else palette.primary,
                modifier = Modifier.size(dimensionResource(R.dimen.modern_player_transport_icon)),
            )
        }
    }

    Box(Modifier.fillMaxWidth()) {
        if (focused) {
            Text(
                text = stringResource(
                    if (playPause.showPlay) {
                        androidx.leanback.R.string.lb_playback_controls_play
                    } else {
                        androidx.leanback.R.string.lb_playback_controls_pause
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = labelTop),
            )
        }
    }
}

/** The progress of [positionMs] in [durationMs], clamped to 0..1 (0 when the duration is unknown). */
private fun fraction(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/** As PlaybackTransportRowPresenter#formatTime: hours only when there are some. */
private fun formatTime(ms: Long): String =
    if (ms < 0) "--" else com.liskovsoft.googlecommon.common.helpers.ServiceHelper.millisToTimeText(ms)

private const val TICK_MS = 250
