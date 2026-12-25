@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.playback

import android.content.Context
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil3.compose.AsyncImage
import com.campsite1191.cove.R
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.tabularNumerals
import com.campsite1191.cove.util.ChannelAvatars
import kotlin.math.max
import kotlin.math.min

/**
 * Shorts screen: vertical video on the start side, details and actions on the end side.
 * The background is drawn around the video area, and the video surface shows through it.
 */
class ShortsOverlay(context: Context) : FrameLayout(context) {

    interface Listener {
        fun onShortsAction(actionId: Int)
        fun onShortsNext()
        fun onShortsPrevious()
        fun onShortsTogglePlayback()
        fun onShortsMore()
        fun isShortsActionActive(actionId: Int): Boolean
        val shortsPositionMs: Long
        val shortsDurationMs: Long
        fun isShortsPlaying(): Boolean
    }

    private var listener: Listener? = null
    private var channelIconRequest = 0

    private val titleState = mutableStateOf("")
    private val authorState = mutableStateOf("")
    private val channelIconUrlState = mutableStateOf<String?>(null)
    private val channelGroupDrawableState = mutableStateOf<Drawable?>(null)
    private val subscribedState = mutableStateOf(false)
    private val likeActiveState = mutableStateOf(false)
    private val dislikeActiveState = mutableStateOf(false)
    private val chatActiveState = mutableStateOf(false)

    private val videoRectState = mutableStateOf(RectF())
    private val progressState = mutableFloatStateOf(0f)
    private val pausedState = mutableStateOf(false)
    private val positionMsState = mutableLongStateOf(0L)
    private val durationMsState = mutableLongStateOf(0L)

    // -1 = video focused; 0 = channel; 1 = subscribe; 2 = like; 3 = dislike; 4 = comments; 5 = more
    private val panelFocusIndexState = mutableIntStateOf(-1)
    private val tick = Runnable(::updatePlaybackState)

    init {
        layoutDirection = LAYOUT_DIRECTION_LTR
        visibility = GONE
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setContent {
                CoveTheme {
                    ShortsOverlayContent(
                        title = titleState.value,
                        author = authorState.value,
                        channelIconUrl = channelIconUrlState.value,
                        channelGroupDrawable = channelGroupDrawableState.value,
                        subscribed = subscribedState.value,
                        likeActive = likeActiveState.value,
                        dislikeActive = dislikeActiveState.value,
                        chatActive = chatActiveState.value,
                        videoRect = videoRectState.value,
                        progress = progressState.floatValue,
                        paused = pausedState.value,
                        positionMs = positionMsState.longValue,
                        durationMs = durationMsState.longValue,
                        panelFocusIndex = panelFocusIndexState.intValue,
                        onTriggerItem = { index -> triggerPanelItem(index) }
                    )
                }
            }
        }
        addView(composeView)
    }

    fun updateListener(listener: Listener?) {
        this.listener = listener
    }

    fun bind(video: Video) {
        titleState.value = video.displayTitle().orEmpty()
        authorState.value = video.displayAuthor().orEmpty()
        channelIconUrlState.value = null
        channelGroupDrawableState.value = null
        refreshActions()
    }

    /**
     * A collaboration's first two channels as a group (see ChannelAvatars).
     */
    fun updateChannelIcons(urls: List<String>?) {
        val request = ++channelIconRequest
        if (urls.isNullOrEmpty()) {
            channelIconUrlState.value = null
            channelGroupDrawableState.value = null
            return
        }
        if (urls.size == 1) {
            channelGroupDrawableState.value = null
            channelIconUrlState.value = urls[0]
            return
        }
        channelIconUrlState.value = null
        ChannelAvatars.loadGroup(context, urls, resources.getDimensionPixelSize(R.dimen.rail_avatar_size)) { group ->
            if (group != null && request == channelIconRequest) {
                channelGroupDrawableState.value = group
            }
        }
    }

    /**
     * Re-read like/dislike/subscribe states from the player actions.
     */
    fun refreshActions() {
        val l = listener
        subscribedState.value = l != null && l.isShortsActionActive(R.id.action_subscribe)
        likeActiveState.value = l != null && l.isShortsActionActive(R.id.action_thumbs_up)
        dislikeActiveState.value = l != null && l.isShortsActionActive(R.id.action_thumbs_down)
        chatActiveState.value = l != null && l.isShortsActionActive(R.id.action_chat)
    }

    fun setVideoRect(left: Int, top: Int, right: Int, bottom: Int) {
        videoRectState.value = RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
    }

    private fun updatePlaybackState() {
        removeCallbacks(tick)
        val l = listener
        if (l == null || !isShown) {
            return
        }
        val duration = l.shortsDurationMs
        val position = max(0L, l.shortsPositionMs)
        progressState.floatValue = if (duration > 0L) min(1f, position / duration.toFloat()) else 0f
        pausedState.value = !l.isShortsPlaying()
        positionMsState.longValue = position
        durationMsState.longValue = duration
        postDelayed(tick, TICK_MS)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updatePlaybackState()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updatePlaybackState()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(tick)
    }

    fun isPanelFocused(): Boolean = panelFocusIndexState.intValue >= 0

    /**
     * Keys while the video (not the panel) is focused.
     */
    fun onVideoKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return isHandledKey(event.keyCode)
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                requireNotNull(listener).onShortsNext()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                requireNotNull(listener).onShortsPrevious()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                requireNotNull(listener).onShortsTogglePlayback()
                post { updatePlaybackState() }
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                panelFocusIndexState.intValue = 0
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> return true
        }
        return false
    }

    /**
     * Keys while the right-side panel is focused.
     */
    fun onPanelKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return false
        }
        val current = panelFocusIndexState.intValue
        if (current < 0) return false

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                panelFocusIndexState.intValue = when (current) {
                    0 -> 1
                    1 -> 2
                    else -> current
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                panelFocusIndexState.intValue = when (current) {
                    in 2..5 -> 1
                    1 -> 0
                    else -> 0
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (current in 2..4) {
                    panelFocusIndexState.intValue = current + 1
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                panelFocusIndexState.intValue = if (current in 3..5) current - 1 else -1
                return true
            }
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                panelFocusIndexState.intValue = -1
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A -> {
                if (event.repeatCount == 0) {
                    triggerPanelItem(current)
                }
                return true
            }
        }
        return false
    }

    private fun triggerPanelItem(index: Int) {
        val l = listener ?: return
        when (index) {
            0 -> l.onShortsAction(R.id.action_channel)
            1 -> {
                l.onShortsAction(R.id.action_subscribe)
                postDelayed({ refreshActions() }, 500)
            }
            2 -> {
                l.onShortsAction(R.id.action_thumbs_up)
                postDelayed({ refreshActions() }, 500)
            }
            3 -> {
                l.onShortsAction(R.id.action_thumbs_down)
                postDelayed({ refreshActions() }, 500)
            }
            4 -> {
                l.onShortsAction(R.id.action_chat)
                postDelayed({ refreshActions() }, 500)
            }
            5 -> l.onShortsMore()
        }
    }

    companion object {
        private const val TICK_MS = 250L

        private fun isHandledKey(keyCode: Int): Boolean =
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
                keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                keyCode == KeyEvent.KEYCODE_ENTER ||
                keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                keyCode == KeyEvent.KEYCODE_DPAD_RIGHT

        fun inflate(parent: ViewGroup): ShortsOverlay = ShortsOverlay(parent.context).also {
            it.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }
}

@Composable
private fun ShortsOverlayContent(
    title: String,
    author: String,
    channelIconUrl: String?,
    channelGroupDrawable: Drawable?,
    subscribed: Boolean,
    likeActive: Boolean,
    dislikeActive: Boolean,
    chatActive: Boolean,
    videoRect: RectF,
    progress: Float,
    paused: Boolean,
    positionMs: Long,
    durationMs: Long,
    panelFocusIndex: Int,
    onTriggerItem: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val videoRadiusPx = with(density) { dimensionResource(R.dimen.shorts_video_radius).toPx() }
    val progressHeightPx = with(density) { dimensionResource(R.dimen.shorts_progress_height).toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Cutout background around the vertical video + bottom progress bar
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bgPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                if (!videoRect.isEmpty) {
                    addRoundRect(
                        RoundRect(
                            left = videoRect.left,
                            top = videoRect.top,
                            right = videoRect.right,
                            bottom = videoRect.bottom,
                            cornerRadius = CornerRadius(videoRadiusPx, videoRadiusPx)
                        )
                    )
                }
            }
            drawPath(bgPath, color = colorScheme.background)

            if (!videoRect.isEmpty) {
                val clip = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = videoRect.left,
                            top = videoRect.top,
                            right = videoRect.right,
                            bottom = videoRect.bottom,
                            cornerRadius = CornerRadius(videoRadiusPx, videoRadiusPx)
                        )
                    )
                }
                clipPath(clip) {
                    val top = videoRect.bottom - progressHeightPx
                    drawRect(
                        color = colorScheme.onSurface.copy(alpha = 0.25f),
                        topLeft = Offset(videoRect.left, top),
                        size = Size(videoRect.width(), progressHeightPx)
                    )
                    drawRect(
                        color = colorScheme.primary,
                        topLeft = Offset(videoRect.left, top),
                        size = Size(videoRect.width() * progress, progressHeightPx)
                    )
                }
            }
        }

        // Paused play badge & time pill over the video
        if (paused && !videoRect.isEmpty) {
            val stateSize = dimensionResource(R.dimen.shorts_state_size)
            val stateSizePx = with(density) { stateSize.roundToPx() }
            val cx = ((videoRect.left + videoRect.right) / 2f).toInt() - stateSizePx / 2
            val cy = ((videoRect.top + videoRect.bottom) / 2f).toInt() - stateSizePx / 2
            Surface(
                modifier = Modifier
                    .offset { IntOffset(cx, cy) }
                    .size(stateSize),
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                contentColor = colorScheme.onSurface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_arrow_filled),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            if (durationMs > 0L) {
                val timeMarginPx = with(density) { dimensionResource(R.dimen.shorts_time_margin).roundToPx() }
                val tx = videoRect.left.toInt() + timeMarginPx
                val ty = videoRect.bottom.toInt() - timeMarginPx - with(density) { 28.dp.roundToPx() }
                Surface(
                    modifier = Modifier.offset { IntOffset(tx, ty) },
                    shape = CircleShape,
                    color = colorScheme.scrim.copy(alpha = 0.78f),
                    contentColor = Color.White
                ) {
                    Text(
                        text = stringResource(
                            R.string.shorts_time,
                            ServiceHelper.millisToTimeText(positionMs),
                            ServiceHelper.millisToTimeText(durationMs)
                        ),
                        style = MaterialTheme.typography.labelMedium.tabularNumerals(),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Right-side details & actions panel
        Column(
            modifier = Modifier
                .padding(
                    start = dimensionResource(R.dimen.shorts_panel_left),
                    top = dimensionResource(R.dimen.shorts_panel_top)
                )
                .width(dimensionResource(R.dimen.shorts_panel_width)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.shorts_row_gap))
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.shorts_padding))
            )

            ShortsPillRow(
                label = author,
                focused = panelFocusIndex == 0,
                active = false,
                onClick = { onTriggerItem(0) },
                leading = {
                    val size = dimensionResource(R.dimen.rail_avatar_size)
                    val groupBitmap = remember(channelGroupDrawable) {
                        channelGroupDrawable?.toBitmap()?.asImageBitmap()
                    }
                    when {
                        channelIconUrl != null -> AsyncImage(
                            model = channelIconUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(size).clip(CircleShape)
                        )
                        groupBitmap != null -> Image(
                            bitmap = groupBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(size).clip(CircleShape)
                        )
                        else -> Box(Modifier.size(size).clip(CircleShape).background(colorScheme.surfaceContainerHighest))
                    }
                }
            )

            ShortsPillRow(
                label = stringResource(if (subscribed) R.string.subscribed_to_channel else R.string.action_subscribe),
                focused = panelFocusIndex == 1,
                active = subscribed,
                onClick = { onTriggerItem(1) },
                leading = {
                    Icon(
                        painter = painterResource(if (subscribed) R.drawable.ic_notifications_filled else R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShortsActionButton(
                    iconRes = ActionStyle.iconOf(R.id.action_thumbs_up, likeActive),
                    description = stringResource(R.string.action_like),
                    focused = panelFocusIndex == 2,
                    active = likeActive,
                    onClick = { onTriggerItem(2) }
                )
                ShortsActionButton(
                    iconRes = ActionStyle.iconOf(R.id.action_thumbs_down, dislikeActive),
                    description = stringResource(R.string.action_dislike),
                    focused = panelFocusIndex == 3,
                    active = dislikeActive,
                    onClick = { onTriggerItem(3) }
                )
                ShortsActionButton(
                    iconRes = ActionStyle.iconOf(R.id.action_chat, chatActive),
                    description = stringResource(R.string.open_comments),
                    focused = panelFocusIndex == 4,
                    active = chatActive,
                    onClick = { onTriggerItem(4) }
                )
                ShortsActionButton(
                    iconRes = R.drawable.ic_more_vert,
                    description = stringResource(R.string.context_menu),
                    focused = panelFocusIndex == 5,
                    active = false,
                    onClick = { onTriggerItem(5) }
                )
            }
        }
    }
}

@Composable
private fun ShortsPillRow(
    label: String,
    focused: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseSurface
            active -> colorScheme.secondaryContainer
            else -> colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "shortsPillContainer"
    )
    val contentColor = when {
        focused -> colorScheme.inverseOnSurface
        active -> colorScheme.onSecondaryContainer
        else -> colorScheme.onSurface
    }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "shortsPillScale"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.shorts_row_height))
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.shorts_padding)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.shorts_padding))
        ) {
            leading()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShortsActionButton(
    iconRes: Int,
    description: String,
    focused: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseSurface
            active -> colorScheme.secondaryContainer
            else -> colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "shortsActionContainer"
    )
    val contentColor = when {
        focused -> colorScheme.inverseOnSurface
        active -> colorScheme.onSecondaryContainer
        else -> colorScheme.onSurface
    }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "shortsActionScale"
    )

    Surface(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
