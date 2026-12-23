package com.campsite1191.cove.ui.modern.playback

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.core.view.isNotEmpty
import androidx.media3.common.Player
import androidx.media3.ui.compose.indicators.TimeText
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.ui.modern.compose.CoveTheme
import com.campsite1191.cove.ui.modern.compose.Palette
import com.campsite1191.cove.ui.modern.compose.rememberPalette
import com.campsite1191.cove.util.helpers.DateHelper

/**
 * What the Compose transport row shows, fed by [ModernPlaybackFragment] and the player glue:
 * the player (null while none is made), the quality line and the seek bar segments.
 */
class TransportState {
    var player by mutableStateOf<Player?>(null)
    var quality by mutableStateOf("")
    var segments by mutableStateOf<List<SeekBarSegment>>(emptyList())

    /** The storyboard preview above the seek bar while scrubbing, null when there is none. */
    var seekPreview by mutableStateOf<SeekPreviewState?>(null)
    var focusRequest by mutableStateOf(TransportFocus.NONE)

    /** The action pills, in the player's action order (see [ModernVideoPlayerGlue]). */
    var pills by mutableStateOf<List<TransportPill>>(emptyList())

    /** The pill to focus on the next frame, if any. */
    internal var pillFocusRequest by mutableStateOf<Int?>(null)

    internal val playPauseRequester = FocusRequester()
    internal val seekRequester = FocusRequester()
    private val pillRequesters = HashMap<Int, FocusRequester>()

    /** Asks the row to move its focus to play/pause on the next frame. */
    fun requestPlayPauseFocus() {
        focusRequest = TransportFocus.PLAY_PAUSE
    }

    /** Asks the row to move its focus to the seek bar on the next frame. */
    fun requestSeekFocus() {
        focusRequest = TransportFocus.SEEK
    }

    /**
     * Asks the row to move its focus to the nearest pill on that side: the first one after
     * play/pause when [forward], the last one before it otherwise.
     * @return false when there is no pill on that side
     */
    fun requestPillFocus(forward: Boolean): Boolean {
        val start = pills.filter { it.group == ActionStyle.GROUP_LEFT }
        val end = pills.filter { it.group != ActionStyle.GROUP_LEFT }
        val target = (if (forward) end.firstOrNull() else start.lastOrNull()) ?: return false
        pillFocusRequest = target.actionId
        return true
    }

    internal fun requesterFor(actionId: Int): FocusRequester = pillRequesters.getOrPut(actionId) { FocusRequester() }
}

/** Where the transport row should put the focus (see [TransportState.focusRequest]). */
enum class TransportFocus { NONE, PLAY_PAUSE, SEEK }

/** What the transport row asks the player fragment to do. */
interface TransportCallbacks {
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

    /** An action pill was pressed. */
    fun onPillClicked(pill: TransportPill)

    /** An action pill was held: the same long click the Leanback controls row sent. */
    fun onPillLongClicked(pill: TransportPill): Boolean
}

/** Sets the transport row content. For the Java side (ModernPlaybackFragment), which owns the player. */
fun ComposeView.setTransportContent(state: TransportState, callbacks: TransportCallbacks) {
    setContent {
        CoveTheme {
            TransportRow(state, callbacks)
        }
    }
}

/**
 * The transport of the modern player in Compose: the time line (elapsed • remaining, quality •
 * duration), the seek bar with the buffered part and the chapter segments, and the centered
 * play/pause button with its label.
 */
@Composable
fun TransportRow(state: TransportState, callbacks: TransportCallbacks) {
    val player = state.player ?: return

    LaunchedEffect(state.focusRequest) {
        android.util.Log.d("EE_DBG", "TransportRow focusRequest=${state.focusRequest}")
        when (state.focusRequest) {
            TransportFocus.PLAY_PAUSE -> state.playPauseRequester.requestFocus()

            TransportFocus.SEEK -> {
                try {
                    state.seekRequester.requestFocus()
                    android.util.Log.d("EE_DBG", "seekRequester.requestFocus returned")
                } catch (t: Throwable) {
                    android.util.Log.e("EE_DBG", "seekRequester.requestFocus failed", t)
                }
            }

            TransportFocus.NONE -> {}
        }
        state.focusRequest = TransportFocus.NONE
    }

    // Media3's own ticker: the position while playing, and the jumps of a seek
    TimeText(player, tickIntervalMs = TICK_MS) {
        val progress: ProgressStateWithTickInterval = this
        val palette = rememberPalette()
        val margin = dimensionResource(R.dimen.player_margin)
        val context = LocalContext.current
        val playerData = remember(context) { PlayerDataEntryPoint.from(context) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = margin)
        ) {
            TimeLine(progress, state, playerData, palette)
            Spacer(Modifier.height(dimensionResource(R.dimen.player_seek_top)))
            TransportSeekBar(progress, state, callbacks, palette)
            Spacer(Modifier.height(dimensionResource(R.dimen.player_seek_bottom)))
            TransportControls(player, state, callbacks, palette)
        }
    }
}

/** Elapsed • remaining (or ending time) at the start, quality • duration at the end. */
@Composable
private fun TimeLine(
    progress: ProgressStateWithTickInterval,
    state: TransportState,
    playerData: PlayerData,
    palette: Palette
) {
    val positionMs = progress.currentPositionMs.coerceAtLeast(0)
    val durationMs = progress.durationMs
    val speed = state.player?.playbackParameters?.speed ?: 1f
    val remainingMs = ((durationMs - positionMs) / speed).toLong().coerceAtLeast(0)
    val isLive = state.player?.isCurrentMediaItemLive == true
    val style = MaterialTheme.typography.labelSmall

    Row(Modifier.fillMaxWidth().height(dimensionResource(R.dimen.player_time_height))) {
        Row {
            TimeLabel(formatTime(positionMs), style)
            if (durationMs > 0 && !isLive) {
                Separator(style, palette)
                when {
                    playerData.isRemainingTimeEnabled -> TimeLabel("- ${formatTime(remainingMs)}", style)

                    playerData.isEndingTimeEnabled -> TimeLabel(
                        stringResource(CommonR.string.player_ending_time, DateHelper.toShortTime(System.currentTimeMillis() + remainingMs)),
                        style
                    )
                }
            }
        }

        Spacer(Modifier.width(dimensionResource(R.dimen.player_time_gap)))

        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            if (state.quality.isNotEmpty()) {
                Text(
                    text = state.quality,
                    style = style,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Separator(style, palette)
            }
            TimeLabel(if (isLive) stringResource(CommonR.string.badge_live) else formatTime(durationMs), style)
        }
    }
}

@Composable
private fun TimeLabel(text: String, style: androidx.compose.ui.text.TextStyle) {
    Text(text = text, style = style, maxLines = 1)
}

/** The dot between two labels (as Modern.Player.Separator). */
@Composable
private fun Separator(style: androidx.compose.ui.text.TextStyle, palette: Palette) {
    val gap = dimensionResource(R.dimen.player_separator_gap)
    Text(
        text = stringResource(R.string.player_separator),
        style = style,
        color = palette.secondary,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = gap)
    )
}

/**
 * The seek bar: track, buffered part, played part, chapter segments and the knob (always at its
 * active radius, focused or not). Left/right seek, down goes to play/pause, up hides the overlay.
 */
@Composable
private fun TransportSeekBar(
    progress: ProgressStateWithTickInterval,
    state: TransportState,
    callbacks: TransportCallbacks,
    palette: Palette
) {
    var focused by remember { mutableStateOf(false) }
    val accelerator = remember { SeekAccelerator() }
    val context = LocalContext.current
    val seekIntervalMs = remember(context) { PlayerDataEntryPoint.from(context).seekIncrementMs.toLong() }
    val durationMs = progress.durationMs
    val positionMs = progress.currentPositionMs
    val progressFraction = fraction(positionMs, durationMs)
    val bufferedFraction = fraction(progress.bufferedPositionMs, durationMs)
    val barHeight = dimensionResource(R.dimen.player_bar_height)
    val activeBarHeight = dimensionResource(R.dimen.player_bar_active_height)
    val knobRadius = dimensionResource(R.dimen.player_knob_radius)
    val seekHeight = dimensionResource(R.dimen.player_seek_height)
    val preview = state.seekPreview

    // The duration may arrive after the video: the storyboard is made for it then
    LaunchedEffect(preview, durationMs) {
        if (durationMs > 0) preview?.updateDuration(durationMs)
    }

    // Scrubbing is the focused seek bar: its frame follows the position, and leaves with the focus
    LaunchedEffect(preview, focused, positionMs) {
        if (focused) preview?.preview(positionMs) else preview?.clear()
    }

    Box(Modifier.fillMaxWidth().height(seekHeight)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(state.seekRequester)
                .focusProperties { down = state.playPauseRequester }
                .onFocusChanged {
                    focused = it.isFocused
                    android.util.Log.d("EE_DBG", "seekbar onFocusChanged focused=${it.isFocused}")
                }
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
                }
                .focusable()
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
                cornerRadius = corner
            )
            drawRoundRect(
                color = palette.surface30,
                topLeft = Offset(trackInset, centerY - height / 2f),
                size = Size(trackWidth * bufferedFraction, height),
                cornerRadius = corner
            )
            drawRoundRect(
                color = palette.accent,
                topLeft = Offset(trackInset, centerY - height / 2f),
                size = Size(trackWidth * progressFraction, height),
                cornerRadius = corner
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
                    cornerRadius = corner
                )
            }

            drawCircle(
                color = palette.focusedPill,
                radius = radius,
                center = Offset(radius + progressWidth * progressFraction, centerY)
            )
        }

        val frame = preview?.bitmap
        if (focused && frame != null) {
            SeekPreview(
                bitmap = frame,
                time = formatTime(preview.timeMs),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -seekHeight)
            )
        }
    }
}

/**
 * The storyboard frame and its time, above the seek bar: a 16:9 thumbnail over a rounded dark
 * pill with the time.
 */
@Composable
private fun SeekPreview(bitmap: Bitmap, time: String, modifier: Modifier = Modifier) {
    val corner = RoundedCornerShape(dimensionResource(R.dimen.player_seek_preview_corner))
    val gap = dimensionResource(R.dimen.player_seek_preview_gap)

    Column(modifier.wrapContentHeight(Alignment.Bottom, unbounded = true), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(dimensionResource(R.dimen.player_seek_preview_width))
                .aspectRatio(16f / 9f)
                .clip(corner)
                .background(Color.Black)
        )
        Spacer(Modifier.height(gap))
        Text(
            text = time,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .background(Color.Black.copy(alpha = PREVIEW_PILL_ALPHA), corner)
                .padding(horizontal = gap, vertical = gap)
        )
    }
}

/** A seek key: steps on press and on the repeats of a held key (the longer it is held, the bigger). */
private fun onSeekKey(
    event: KeyEvent,
    accelerator: SeekAccelerator,
    intervalMs: Long,
    forward: Boolean,
    callbacks: TransportCallbacks
): Boolean {
    when (event.type) {
        KeyEventType.KeyDown -> callbacks.onSeekBy(
            (if (forward) 1 else -1) * accelerator.nextStepMs(intervalMs, event.nativeKeyEvent.repeatCount > 0)
        )

        KeyEventType.KeyUp -> accelerator.reset()
    }

    return true
}

/** The step of a seek made with the keys: the seek interval, growing only while a key is held. */
internal class SeekAccelerator(private val clock: () -> Long = { SystemClock.uptimeMillis() }) {
    private var stepMs = -1L
    private var lastIncreaseMs = 0L

    fun reset() {
        stepMs = -1
    }

    fun nextStepMs(intervalMs: Long, isKeyRepeat: Boolean): Long {
        val nowMs = clock()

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
    state: TransportState,
    callbacks: TransportCallbacks,
    palette: Palette
) {
    val playPause = rememberPlayPauseButtonState(player)
    var focused by remember { mutableStateOf(false) }
    val size = dimensionResource(R.dimen.player_play_button)
    val labelTop = dimensionResource(R.dimen.player_label_top)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(size),
        contentAlignment = Alignment.Center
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
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    if (playPause.showPlay) R.drawable.ic_play_arrow_filled else R.drawable.ic_pause_filled
                ),
                contentDescription = stringResource(
                    if (playPause.showPlay) {
                        R.string.player_play
                    } else {
                        R.string.player_pause
                    }
                ),
                tint = if (focused) palette.onFocusedPill else palette.primary,
                modifier = Modifier.size(dimensionResource(R.dimen.player_transport_icon))
            )
        }
    }

    Box(Modifier.fillMaxWidth()) {
        if (focused) {
            Text(
                text = stringResource(
                    if (playPause.showPlay) {
                        R.string.player_play
                    } else {
                        R.string.player_pause
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = labelTop)
            )
        }
    }
}

/**
 * The play/pause in the middle, the action pills of the controls row on both sides: the start
 * group at the start, the social and other groups at the end (as ActionStyle groups them).
 */
@Composable
private fun TransportControls(
    player: Player,
    state: TransportState,
    callbacks: TransportCallbacks,
    palette: Palette
) {
    val playSize = dimensionResource(R.dimen.player_play_button)
    val buttonSize = dimensionResource(R.dimen.player_button)
    val compactButtonSize = dimensionResource(R.dimen.player_button_compact)
    val centerGap = dimensionResource(R.dimen.player_center_gap)
    val start = remember(state.pills) { state.pills.filter { it.group == ActionStyle.GROUP_LEFT } }
    val end = remember(state.pills) {
        state.pills.filter { it.group == ActionStyle.GROUP_SOCIAL } +
            state.pills.filter { it.group != ActionStyle.GROUP_LEFT && it.group != ActionStyle.GROUP_SOCIAL }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Many buttons: narrower buttons, as the ControlBar does, so the pills stay off play/pause
        val needed = buttonSize * (start.size + end.size) + playSize + centerGap * 2
        val pillButtonSize = if (needed > maxWidth) compactButtonSize else buttonSize

        PlayPause(player, state, callbacks, palette)

        if (start.isNotEmpty()) {
            PillGroup(
                pills = start,
                isStart = true,
                state = state,
                callbacks = callbacks,
                palette = palette,
                buttonWidth = pillButtonSize,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }

        if (end.isNotEmpty()) {
            PillGroup(
                pills = end,
                isStart = false,
                state = state,
                callbacks = callbacks,
                palette = palette,
                buttonWidth = pillButtonSize,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

/**
 * One side's pill (the bar draws one pill around the side's buttons): its buttons side by side,
 * the focus moving through them and to play/pause at the inner edge.
 */
@Composable
private fun PillGroup(
    pills: List<TransportPill>,
    isStart: Boolean,
    state: TransportState,
    callbacks: TransportCallbacks,
    palette: Palette,
    buttonWidth: Dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            .height(dimensionResource(R.dimen.player_controls_height))
            .background(palette.surface20, shape)
            .border(dimensionResource(R.dimen.player_pill_border), palette.surface20, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        pills.forEachIndexed { index, pill ->
            val previous = when {
                index > 0 -> state.requesterFor(pills[index - 1].actionId)
                !isStart -> state.playPauseRequester
                else -> null
            }
            val next = when {
                index < pills.lastIndex -> state.requesterFor(pills[index + 1].actionId)
                isStart -> state.playPauseRequester
                else -> null
            }

            Pill(
                pill = pill,
                requester = remember(pill.actionId) { state.requesterFor(pill.actionId) },
                previous = previous,
                next = next,
                state = state,
                callbacks = callbacks,
                palette = palette,
                buttonWidth = buttonWidth
            )
        }
    }
}

/**
 * One action pill: its icon (the action's own drawable), the focused pill behind it, and the
 * action's content description. A held OK is the long click the Leanback button had.
 */
@Composable
private fun Pill(
    pill: TransportPill,
    requester: FocusRequester,
    previous: FocusRequester?,
    next: FocusRequester?,
    state: TransportState,
    callbacks: TransportCallbacks,
    palette: Palette,
    buttonWidth: Dp
) {
    var focused by remember { mutableStateOf(false) }
    var longClicked by remember { mutableStateOf(false) }
    val painter = rememberDrawablePainter(pill.icon)
    val avatar = ActionStyle.shapeOf(pill.actionId) == ActionStyle.SHAPE_AVATAR
    val tintable = !avatar
    val description = pill.contentDescription?.toString().orEmpty()

    LaunchedEffect(state.pillFocusRequest, pill.actionId) {
        if (state.pillFocusRequest == pill.actionId) {
            requester.requestFocus()
            state.pillFocusRequest = null
        }
    }

    Box(
        modifier = Modifier
            .width(buttonWidth)
            .height(dimensionResource(R.dimen.player_button))
            .focusRequester(requester)
            .focusProperties {
                up = state.seekRequester
                if (previous != null) {
                    left = previous
                }
                if (next != null) {
                    right = next
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                val center = event.key == Key.DirectionCenter || event.key == Key.Enter

                when {
                    // A held OK: the long click, once, and its release doesn't click
                    center && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount > 0 -> {
                        if (!longClicked) {
                            longClicked = true
                            callbacks.onPillLongClicked(pill)
                        }
                        true
                    }

                    center && event.type == KeyEventType.KeyUp && longClicked -> {
                        longClicked = false
                        true
                    }

                    else -> false
                }
            }
            .clickable { callbacks.onPillClicked(pill) }
            .background(if (focused) palette.focusedPill else Color.Transparent, CircleShape)
            .semantics {
                if (description.isNotEmpty()) {
                    contentDescription = description
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = null,
                colorFilter = if (tintable) {
                    ColorFilter.tint(if (focused) palette.onFocusedPill else palette.primary)
                } else {
                    null
                },
                modifier = Modifier
                    .size(dimensionResource(R.dimen.player_button_icon))
                    .alpha(if (tintable || focused) 1f else AVATAR_UNFOCUSED_ALPHA)
            )
        } else if (pill.label != null) {
            Text(
                text = pill.label.toString(),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

/** The channel avatar of an unfocused pill: dimmed with it, still recognizable. */
private const val AVATAR_UNFOCUSED_ALPHA = 0.65f

/** The seek preview's time pill, dark enough to read over any frame. */
private const val PREVIEW_PILL_ALPHA = 0.7f

/** The progress of [positionMs] in [durationMs], clamped to 0..1 (0 when the duration is unknown). */
private fun fraction(positionMs: Long, durationMs: Long): Float = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/** As PlaybackTransportRowPresenter#formatTime: hours only when there are some. */
private fun formatTime(ms: Long): String = if (ms < 0) "--" else com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper.millisToTimeText(ms)

private const val TICK_MS = 250
