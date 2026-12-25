@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.playback

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.ui.compose.indicators.TimeText
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.playback.models.controllers.LiveEdge
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.tabularNumerals
import com.campsite1191.cove.util.helpers.DateHelper
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay


/**
 * What the Compose transport row shows, fed by [ComposePlaybackController] and the player glue:
 * the player (null while none is made), the quality line and the seek bar segments.
 */
@Stable
class TransportState {
    var player by mutableStateOf<Player?>(null)
    var quality by mutableStateOf("")
    var segments by mutableStateOf<ImmutableList<SeekBarSegment>>(persistentListOf())
    var chapters by mutableStateOf<ImmutableList<ChapterItem>>(persistentListOf())
    var isVisible by mutableStateOf(false)
    var isLive by mutableStateOf(false)
    var isBufferOnStreamsDisabled by mutableStateOf(false)
    var liveDurationProvider: () -> Long = { 0L }

    /** The storyboard preview above the seek bar while scrubbing, null when there is none. */
    var seekPreview by mutableStateOf<SeekPreviewState?>(null)
    var focusRequest by mutableStateOf(TransportFocus.NONE)

    /** The action pills, in the player's action order (see [CoveVideoPlayerGlue]). */
    var pills by mutableStateOf<ImmutableList<TransportPill>>(persistentListOf())

    /** The pill to focus on the next frame, if any. */
    internal var pillFocusRequest by mutableStateOf<Int?>(null)

    internal val playPauseRequester = FocusRequester()
    internal val seekRequester = FocusRequester()
    internal val goLiveRequester = FocusRequester()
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

    /** Go Live pill was pressed on a live stream behind the live edge. */
    fun onLiveClicked() {}
}

internal fun behindLiveMs(positionMs: Long, durationMs: Long, isLive: Boolean): Long {
    if (!isLive || durationMs <= 0L) return 0L
    return (durationMs - positionMs).coerceAtLeast(0L)
}

internal fun formatBehindLive(behindMs: Long): String = "-${formatTime(behindMs)}"

/** Sets the transport row content. For the Java side (ComposePlaybackController), which owns the player. */
fun ComposeView.setTransportContent(state: TransportState, callbacks: TransportCallbacks) {
    setContent {
        CoveTheme {
            TransportRow(state, callbacks)
        }
    }
}

/**
 * The transport of the Cove player in Compose: the time line (elapsed • remaining, quality •
 * duration), the seek bar with the buffered part and the chapter segments, and the centered
 * play/pause button with its label.
 */
@Composable
fun TransportRow(state: TransportState, callbacks: TransportCallbacks) {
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
        val margin = dimensionResource(R.dimen.player_margin)
        val context = LocalContext.current
        val playerData = remember(context) { PlayerDataEntryPoint.from(context) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = margin)
        ) {
            TimeLine(progress, state, playerData, callbacks)
            Spacer(Modifier.height(dimensionResource(R.dimen.player_seek_top)))
            TransportSeekBar(player, progress, state, callbacks)
            Spacer(Modifier.height(dimensionResource(R.dimen.player_seek_bottom)))
            TransportControls(player, state, callbacks)
        }
    }
}

/** Elapsed • remaining (or ending time) at the start, quality • duration at the end. */
@Composable
private fun TimeLine(
    progress: ProgressStateWithTickInterval,
    state: TransportState,
    playerData: PlayerData,
    callbacks: TransportCallbacks
) {
    val positionMs = progress.currentPositionMs.coerceAtLeast(0)
    val effectiveLive = state.isLive || state.player?.isCurrentMediaItemLive == true
    var liveTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(effectiveLive, state.isVisible) {
        if (!effectiveLive || !state.isVisible) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            liveTick++
        }
    }
    val durationMs = if (effectiveLive) {
        val _tick = liveTick
        state.liveDurationProvider().takeIf { it > 0L } ?: progress.durationMs
    } else {
        progress.durationMs
    }
    val speed = state.player?.playbackParameters?.speed ?: 1f
    val remainingMs = ((durationMs - positionMs) / speed).toLong().coerceAtLeast(0)
    val isLive = effectiveLive
    val behindLive = behindLiveMs(positionMs, durationMs, isLive)
    val showGoLivePill = isLive && durationMs > 0L && LiveEdge.isBehind(durationMs, positionMs, state.isBufferOnStreamsDisabled)
    val style = MaterialTheme.typography.labelSmall.tabularNumerals()
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth().height(dimensionResource(R.dimen.player_time_height)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val activeChapter = findChapterAt(state.chapters, positionMs)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimeLabel(formatTime(positionMs), style)
            if (durationMs > 0 && !isLive) {
                Separator(style)
                when {
                    playerData.isRemainingTimeEnabled -> TimeLabel("- ${formatTime(remainingMs)}", style)

                    playerData.isEndingTimeEnabled -> TimeLabel(
                        stringResource(CommonR.string.player_ending_time, DateHelper.toShortTime(System.currentTimeMillis() + remainingMs)),
                        style
                    )
                }
            }
            if (!activeChapter?.title.isNullOrBlank()) {
                Separator(style)
                Text(
                    text = activeChapter.title.orEmpty(),
                    style = style,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        Spacer(Modifier.width(dimensionResource(R.dimen.player_time_gap)))

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.quality.isNotEmpty()) {
                Text(
                    text = state.quality,
                    style = style,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.75f))
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                )
                Separator(style)
            }
            if (showGoLivePill) {
                var goLiveFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .focusRequester(state.goLiveRequester)
                        .focusProperties { down = state.seekRequester }
                        .onFocusChanged { goLiveFocused = it.isFocused }
                        .onKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                callbacks.onTopEdgeFocused()
                                true
                            } else {
                                false
                            }
                        }
                        .clip(CircleShape)
                        .background(if (goLiveFocused) colorScheme.inverseSurface else colorScheme.errorContainer)
                        .clickable { callbacks.onLiveClicked() }
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${stringResource(CommonR.string.badge_live)} • ${formatBehindLive(behindLive)}",
                        style = style,
                        color = if (goLiveFocused) colorScheme.inverseOnSurface else colorScheme.onErrorContainer,
                        maxLines = 1
                    )
                }
            } else {
                TimeLabel(if (isLive) stringResource(CommonR.string.badge_live) else formatTime(durationMs), style)
            }
        }
    }
}

@Composable
private fun TimeLabel(text: String, style: androidx.compose.ui.text.TextStyle) {
    Text(text = text, style = style, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
}

/** The dot between two labels (as Cove.Player.Separator). */
@Composable
private fun Separator(style: androidx.compose.ui.text.TextStyle) {
    val gap = dimensionResource(R.dimen.player_separator_gap)
    Text(
        text = stringResource(R.string.player_separator),
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    player: Player,
    progress: ProgressStateWithTickInterval,
    state: TransportState,
    callbacks: TransportCallbacks
) {
    var focused by remember { mutableStateOf(false) }
    val accelerator = remember { SeekAccelerator() }
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val seekIntervalMs = remember(context) { PlayerDataEntryPoint.from(context).seekIncrementMs.toLong() }
    val effectiveLive = state.isLive || player.isCurrentMediaItemLive
    val durationMs = if (effectiveLive) {
        state.liveDurationProvider().takeIf { it > 0L } ?: progress.durationMs
    } else {
        progress.durationMs
    }
    val positionMs = progress.currentPositionMs
    val showGoLivePill = effectiveLive &&
        durationMs > 0L &&
        LiveEdge.isBehind(durationMs, positionMs, state.isBufferOnStreamsDisabled)
    val progressFraction = fraction(positionMs, durationMs)
    val bufferedFraction = fraction(progress.bufferedPositionMs, durationMs)
    val barHeight = dimensionResource(R.dimen.player_bar_height)
    val activeBarHeight = dimensionResource(R.dimen.player_bar_active_height)
    val seekHeight = dimensionResource(R.dimen.player_seek_height)
    val preview = state.seekPreview
    val isPlaying = !rememberPlayPauseButtonState(player).showPlay

    val waveAmplitude by animateFloatAsState(
        targetValue = if (state.isVisible && isPlaying && !focused) 1f else 0f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "seekWaveAmplitude"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (focused) activeBarHeight else barHeight,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "seekTrackHeight"
    )
    val handleWidth by animateDpAsState(
        targetValue = if (focused) 6.dp else 4.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "seekHandleWidth"
    )
    val handleHeight by animateDpAsState(
        targetValue = if (focused) 22.dp else 16.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "seekHandleHeight"
    )

    var wavePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.isVisible && waveAmplitude > 0.01f) {
        if (!state.isVisible || waveAmplitude <= 0.01f) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = (now - lastNanos) / 1_000_000_000f
            lastNanos = now
            wavePhase = (wavePhase + dt * 1.8f) % 1f
        }
    }

    val wavePath = remember { Path() }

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
                .onFocusChanged { focused = it.isFocused }
                .onKeyEvent { event: KeyEvent ->
                    when (event.key) {
                        Key.DirectionLeft, Key.Minus, Key.MediaRewind -> onSeekKey(event, accelerator, seekIntervalMs, false, callbacks)

                        Key.DirectionRight, Key.Plus, Key.MediaFastForward -> onSeekKey(event, accelerator, seekIntervalMs, true, callbacks)

                        Key.DirectionUp -> {
                            if (event.type == KeyEventType.KeyDown) {
                                if (showGoLivePill) {
                                    state.goLiveRequester.requestFocus()
                                } else {
                                    callbacks.onTopEdgeFocused()
                                }
                            }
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
            val height = trackHeight.toPx()
            val hWidth = handleWidth.toPx()
            val hHeight = handleHeight.toPx()
            val centerY = size.height / 2f
            val corner = CornerRadius(height / 2f)
            val handleX = (hWidth / 2f) + (size.width - hWidth) * progressFraction
            val gapPx = 4.dp.toPx()

            val playedEnd = (handleX - hWidth / 2f - gapPx).coerceAtLeast(0f)
            val unplayedStart = (handleX + hWidth / 2f + gapPx).coerceAtMost(size.width)

            if (unplayedStart < size.width) {
                drawRoundRect(
                    color = colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                    topLeft = Offset(unplayedStart, centerY - height / 2f),
                    size = Size((size.width - unplayedStart).coerceAtLeast(0f), height),
                    cornerRadius = corner
                )
                val bufferedEnd = size.width * bufferedFraction
                if (bufferedEnd > unplayedStart) {
                    drawRoundRect(
                        color = colorScheme.onSurface.copy(alpha = 0.32f),
                        topLeft = Offset(unplayedStart, centerY - height / 2f),
                        size = Size((bufferedEnd - unplayedStart).coerceAtLeast(0f), height),
                        cornerRadius = corner
                    )
                }
            }

            if (playedEnd > 1f) {
                if (waveAmplitude > 0.01f) {
                    val wavelength = 28.dp.toPx()
                    val amp = 2.6.dp.toPx() * waveAmplitude
                    val taper = 10.dp.toPx()
                    val step = 4f
                    wavePath.reset()
                    var x = 0f
                    var first = true
                    while (x <= playedEnd) {
                        val edgeFactor = minOf(x / taper, (playedEnd - x) / taper, 1f).coerceIn(0f, 1f)
                        val y = centerY + sin(2.0 * PI * (x / wavelength - wavePhase)).toFloat() * amp * edgeFactor
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        if (x == playedEnd) break
                        x = (x + step).coerceAtMost(playedEnd)
                    }
                    drawPath(
                        path = wavePath,
                        color = colorScheme.primary,
                        style = Stroke(width = height, cap = StrokeCap.Round)
                    )
                } else {
                    drawRoundRect(
                        color = colorScheme.primary,
                        topLeft = Offset(0f, centerY - height / 2f),
                        size = Size(playedEnd, height),
                        cornerRadius = corner
                    )
                }
            }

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

            if (durationMs > 0L && state.chapters.isNotEmpty()) {
                val notchWidth = 2.dp.toPx()
                val notchColor = colorScheme.background.copy(alpha = 0.85f)
                for (chapter in state.chapters) {
                    if (chapter.startTimeMs <= 0L) continue
                    val x = (fraction(chapter.startTimeMs, durationMs) * size.width)
                        .coerceIn(notchWidth / 2f, size.width - notchWidth / 2f)
                    drawRoundRect(
                        color = notchColor,
                        topLeft = Offset(x - notchWidth / 2f, centerY - height / 2f),
                        size = Size(notchWidth, height),
                        cornerRadius = CornerRadius(notchWidth / 2f)
                    )
                }
            }

            // Crisp dark cutout behind the vertical pill handle for HDR & black-bar contrast
            val outlinePad = 1.5.dp.toPx()
            drawRoundRect(
                color = colorScheme.scrim.copy(alpha = 0.65f),
                topLeft = Offset(handleX - hWidth / 2f - outlinePad, centerY - hHeight / 2f - outlinePad),
                size = Size(hWidth + outlinePad * 2f, hHeight + outlinePad * 2f),
                cornerRadius = CornerRadius(hWidth / 2f + outlinePad)
            )
            drawRoundRect(
                color = colorScheme.inverseSurface,
                topLeft = Offset(handleX - hWidth / 2f, centerY - hHeight / 2f),
                size = Size(hWidth, hHeight),
                cornerRadius = CornerRadius(hWidth / 2f)
            )
        }

        val frame = preview?.bitmap
        val scrubChapter = findChapterAt(state.chapters, positionMs)
        val chapterTitle = scrubChapter?.title?.takeIf { it.isNotBlank() }
        if (focused && (frame != null || chapterTitle != null)) {
            SeekPreview(
                bitmap = frame,
                time = formatTime(preview?.timeMs?.takeIf { frame != null } ?: positionMs),
                chapterTitle = chapterTitle,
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
private fun SeekPreview(
    bitmap: Bitmap?,
    time: String,
    chapterTitle: String?,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val gap = dimensionResource(R.dimen.player_seek_preview_gap)

    Column(modifier.wrapContentHeight(Alignment.Bottom, unbounded = true), horizontalAlignment = Alignment.CenterHorizontally) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(dimensionResource(R.dimen.player_seek_preview_width))
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .border(1.dp, colorScheme.outlineVariant, shape)
                    .background(Color.Black)
            )
            Spacer(Modifier.height(gap))
        }
        val label = if (!chapterTitle.isNullOrBlank()) "$chapterTitle • $time" else time
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmallEmphasized.tabularNumerals(),
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(CircleShape)
                .background(colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
                .padding(horizontal = 10.dp, vertical = 3.dp)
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
    onFocusLabelChanged: (owner: Any, focused: Boolean, label: String?) -> Unit
) {
    val playPause = rememberPlayPauseButtonState(player)
    var focused by remember { mutableStateOf(false) }
    val size = dimensionResource(R.dimen.player_play_button)
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val actionLabel = stringResource(if (playPause.showPlay) R.string.player_play else R.string.player_pause)

    val cornerRadius by animateDpAsState(
        targetValue = if (playPause.showPlay) size / 2 else 14.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "playPauseShape"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.10f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "playPauseScale"
    )
    val container by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else colorScheme.primaryContainer,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "playPauseContainer"
    )
    val content by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onPrimaryContainer,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "playPauseContent"
    )

    LaunchedEffect(focused, actionLabel) {
        if (focused) onFocusLabelChanged("play_pause", true, actionLabel)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .focusRequester(state.playPauseRequester)
                .focusProperties { up = state.seekRequester }
                .onFocusChanged {
                    focused = it.isFocused
                    onFocusLabelChanged("play_pause", it.isFocused, actionLabel)
                }
                .clip(RoundedCornerShape(cornerRadius))
                .background(container)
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
                contentDescription = actionLabel,
                tint = content,
                modifier = Modifier.size(dimensionResource(R.dimen.player_transport_icon))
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
    callbacks: TransportCallbacks
) {
    val playSize = dimensionResource(R.dimen.player_play_button)
    val buttonSize = dimensionResource(R.dimen.player_button)
    val compactButtonSize = dimensionResource(R.dimen.player_button_compact)
    val centerGap = dimensionResource(R.dimen.player_center_gap)
    val labelTop = dimensionResource(R.dimen.player_label_top)
    val start = remember(state.pills) { state.pills.filter { it.group == ActionStyle.GROUP_LEFT } }
    val end = remember(state.pills) {
        state.pills.filter { it.group == ActionStyle.GROUP_SOCIAL } +
            state.pills.filter { it.group != ActionStyle.GROUP_LEFT && it.group != ActionStyle.GROUP_SOCIAL }
    }
    var focusedOwner by remember { mutableStateOf<Any?>(null) }
    var focusedLabel by remember { mutableStateOf<String?>(null) }
    val updateFocusedLabel: (Any, Boolean, String?) -> Unit = { owner, isFocused, label ->
        if (isFocused) {
            focusedOwner = owner
            focusedLabel = label?.takeIf { it.isNotEmpty() }
        } else if (focusedOwner == owner) {
            focusedOwner = null
            focusedLabel = null
        }
    }

    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Many buttons: narrower buttons, as the ControlBar does, so the pills stay off play/pause
            val needed = buttonSize * (start.size + end.size) + playSize + centerGap * 2
            val pillButtonSize = if (needed > maxWidth) compactButtonSize else buttonSize

            PlayPause(
                player = player,
                state = state,
                callbacks = callbacks,
                onFocusLabelChanged = updateFocusedLabel
            )

            if (start.isNotEmpty()) {
                PillGroup(
                    pills = start,
                    isStart = true,
                    state = state,
                    callbacks = callbacks,
                    buttonWidth = pillButtonSize,
                    onFocusLabelChanged = updateFocusedLabel,
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }

            if (end.isNotEmpty()) {
                PillGroup(
                    pills = end,
                    isStart = false,
                    state = state,
                    callbacks = callbacks,
                    buttonWidth = pillButtonSize,
                    onFocusLabelChanged = updateFocusedLabel,
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = labelTop),
            contentAlignment = Alignment.Center
        ) {
            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = focusedLabel,
                transitionSpec = {
                    fadeIn(motionScheme.fastEffectsSpec()) togetherWith fadeOut(motionScheme.fastEffectsSpec())
                },
                label = "focusedTransportTooltip"
            ) { label ->
                if (!label.isNullOrEmpty()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f))
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }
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
    buttonWidth: Dp,
    onFocusLabelChanged: (owner: Any, focused: Boolean, label: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .height(dimensionResource(R.dimen.player_controls_height))
            .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.86f), CircleShape)
            .border(dimensionResource(R.dimen.player_pill_border), colorScheme.outlineVariant.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 3.dp),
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
                buttonWidth = buttonWidth,
                onFocusLabelChanged = onFocusLabelChanged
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
    buttonWidth: Dp,
    onFocusLabelChanged: (owner: Any, focused: Boolean, label: String?) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var longClicked by remember { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val painter = rememberDrawablePainter(pill.icon)
    val avatar = ActionStyle.shapeOf(pill.actionId) == ActionStyle.SHAPE_AVATAR
    val tintable = !avatar
    val description = pill.contentDescription?.toString().orEmpty()
    val tooltip = description.ifEmpty { pill.label?.toString().orEmpty() }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "pillScale"
    )
    val background by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else Color.Transparent,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "pillBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "pillTint"
    )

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
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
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
            .onFocusChanged {
                focused = it.isFocused
                onFocusLabelChanged(pill.actionId, it.isFocused, tooltip)
            }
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
            .background(background, CircleShape)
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
                colorFilter = if (tintable) ColorFilter.tint(iconTint) else null,
                modifier = Modifier
                    .size(dimensionResource(R.dimen.player_button_icon))
                    .alpha(if (tintable || focused) 1f else AVATAR_UNFOCUSED_ALPHA)
            )
        } else if (pill.label != null) {
            Text(
                text = pill.label.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = iconTint,
                maxLines = 1
            )
        }
    }
}

/** The channel avatar of an unfocused pill: dimmed with it, still recognizable. */
private const val AVATAR_UNFOCUSED_ALPHA = 0.65f

/** The progress of [positionMs] in [durationMs], clamped to 0..1 (0 when the duration is unknown). */
private fun fraction(positionMs: Long, durationMs: Long): Float = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/** As PlaybackTransportRowPresenter#formatTime: hours only when there are some. */
private fun formatTime(ms: Long): String = if (ms < 0) "--" else com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper.millisToTimeText(ms)

private const val TICK_MS = 250

internal fun findChapterAt(chapters: List<ChapterItem>, positionMs: Long): ChapterItem? {
    if (chapters.isEmpty() || positionMs < chapters.first().startTimeMs) {
        return null
    }
    var low = 0
    var high = chapters.lastIndex
    var best = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (chapters[mid].startTimeMs <= positionMs) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return if (best >= 0) chapters[best] else null
}
