@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.components

import android.graphics.Typeface
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberPresentationState
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.controllers.VideoLoaderController
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.components.CardMetadata
import com.campsite1191.cove.ui.components.VideoCardKinds
import com.campsite1191.cove.util.ClickbaitRemover
import kotlinx.coroutines.delay

private const val PREVIEW_START_DELAY_MS = 2_000L
private const val FOCUSED_CARD_SCALE = 1.035f

/**
 * One Cove tile (video, playlist, channel or channel tab) drawn in Compose. Sizes, colors, typography,
 * badges, focus ring, playlist stack, inline preview and focus prefetch follow the XML/View card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoCard(
    video: Video,
    thumbWidth: Dp,
    thumbHeight: Dp,
    textAreaHeight: Dp,
    revision: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    scaleOnFocus: Boolean = true,
    focusRequester: FocusRequester? = null,
    onImageReady: (() -> Unit)? = null,
    thumbnailSlotHeight: Dp = thumbHeight,
    onDominantColor: ((Color) -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val resources = LocalResources.current
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
    val kind = VideoCardKinds.kindOf(video)
    val isChannel = kind == VideoCardKinds.KIND_CHANNEL
    val isTab = kind == VideoCardKinds.KIND_TAB
    val isPlaylist = kind == VideoCardKinds.KIND_PLAYLIST

    val mainUiData = remember(context) { MainUIDataEntryPoint.from(context) }
    val previewController = remember(context) { CardPreviewController.from(context) }
    val titleAutoScroll = mainUiData.isCardTextAutoScrollEnabled
    val titleScrollSpeed = mainUiData.cardTextScrollSpeed
    val roundedCorners = mainUiData.isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
    val previewType = mainUiData.cardPreviewType
    val thumbQuality = mainUiData.thumbQuality
    val thumbnailTop = (thumbnailSlotHeight - thumbHeight).coerceAtLeast(0.dp) / 2

    val titleLines = 1
    var focused by remember { mutableStateOf(false) }
    var stackColor by remember(video) { mutableStateOf(colorScheme.surfaceContainerHighest) }
    var dominantColor by remember(video) { mutableStateOf(Color.Transparent) }
    var showPreview by remember(video) { mutableStateOf(false) }
    var wasFocused by remember(video) { mutableStateOf(false) }
    val channelShape = CircleShape
    val isOled = LocalIsOledScheme.current
    val needsStack = isPlaylist
    val needsDominant = focused && onDominantColor != null && !isOled

    val ringAlpha by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "cardFocusRing"
    )
    val focusScale by animateFloatAsState(
        targetValue = if (focused && scaleOnFocus) FOCUSED_CARD_SCALE else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "cardFocusScale"
    )
    val cornerDp by animateDpAsState(
        targetValue = if (focused) 20.dp else 14.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "cardCornerRadius"
    )

    val ringWidthPx = with(density) { 2.5.dp.toPx() }
    val ringGapPx = with(density) { 2.dp.toPx() }
    val ringInsetPx = ringGapPx + ringWidthPx
    val ringRadiusPx = with(density) { (cornerDp + 2.dp).toPx() }
    val stackInsetPx = resources.getDimension(R.dimen.stack_inset)
    val stackHeightPx = resources.getDimension(R.dimen.stack_height)
    val stackGapPx = resources.getDimension(R.dimen.stack_gap)
    val thumbShape = when {
        isChannel -> channelShape
        !roundedCorners -> RectangleShape
        else -> RoundedCornerShape(cornerDp)
    }

    val thumbnailUrl = remember(video.videoId, video.cardImageUrl, video.altCardImageUrl, thumbQuality) {
        ClickbaitRemover.updateThumbnail(video, thumbQuality)
    }

    val titleText = remember(context, video.title, video.aiMarkList, kind, revision) {
        if (isChannel && video.aiMarkList != -1) {
            CardText.addMark(
                context,
                video.title,
                CommonR.string.aislist_mark,
                AiSListFilterDataEntryPoint.from(context).getMarkColor(video.aiMarkList),
                false
            ).toAnnotatedString() ?: AnnotatedString("")
        } else {
            AnnotatedString(video.title ?: "")
        }
    }
    val meta = remember(video, revision) { CardMetadata.parse(CardText.getSecondTitle(video)) }
    val line1Text = remember(context, video, meta, revision) {
        val marks = CardText.getMarks(context, video, false)
        withMarks(marks, meta.line1).toAnnotatedString()
    }
    val badge = remember(context, video, revision) {
        if (video.isShorts && !video.hasNewContent && !video.isLive) {
            video.badge
        } else {
            CardText.getBadgeText(context, video)
        }
    }
    val badgeHighlighted = remember(video, revision) { CardText.isBadgeHighlighted(video) }
    val progress = remember(video.percentWatched, revision) {
        if (video.percentWatched <= 0f) 0f else (maxOf(video.percentWatched, 1f) / 100f).coerceAtMost(1f)
    }

    LaunchedEffect(focused, video.videoId, previewType, kind) {
        if (focused && kind == VideoCardKinds.KIND_VIDEO && !video.videoId.isNullOrEmpty()) {
            wasFocused = true
            delay(VideoLoaderController.FOCUS_PREFETCH_DWELL_MS)
            VideoLoaderController.prefetchFocused(video)
            if (previewType != MainUIData.CARD_PREVIEW_DISABLED) {
                delay(PREVIEW_START_DELAY_MS - VideoLoaderController.FOCUS_PREFETCH_DWELL_MS)
                if (previewController.canOpen()) {
                    showPreview = true
                }
            }
        } else {
            showPreview = false
            if (wasFocused && !focused) {
                wasFocused = false
                VideoLoaderController.onFocusLeft(video)
            }
        }
    }

    val marquee = focused && titleAutoScroll && !isTab
    val cardModifier = Modifier
        .width(thumbWidth)
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .onFocusChanged { state ->
            focused = state.isFocused
            if (state.isFocused && dominantColor != Color.Transparent) {
                onDominantColor?.invoke(dominantColor)
            }
            onFocusChanged(state.isFocused)
        }
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                showPreview = false
                previewController.releaseNow()
                onClick()
            },
            onLongClick = onLongClick
        )
        .graphicsLayer {
            scaleX = focusScale
            scaleY = focusScale
        }
        .drawWithContent {
            val thumbHeightPx = thumbHeight.toPx()
            val thumbnailTopPx = thumbnailTop.toPx()
            val widthPx = size.width

            if (isPlaylist) {
                val inset = stackInsetPx
                val stackBottom = thumbnailTopPx - stackGapPx
                val stackTop = stackBottom - stackHeightPx
                drawRoundRect(
                    color = stackColor,
                    topLeft = Offset(inset, stackTop),
                    size = Size((widthPx - inset * 2).coerceAtLeast(0f), stackHeightPx),
                    cornerRadius = CornerRadius(stackHeightPx / 2f, stackHeightPx / 2f)
                )
            }

            drawContent()

            if (ringAlpha > 0f) {
                val half = ringWidthPx / 2f
                val left = -ringInsetPx + half
                val top = thumbnailTopPx - ringInsetPx + half
                val right = widthPx + ringInsetPx - half
                val bottom = thumbnailTopPx + thumbHeightPx + ringInsetPx - half
                val radius = if (isChannel) (right - left) / 2f else ringRadiusPx
                drawRoundRect(
                    color = colorScheme.inverseSurface.copy(alpha = ringAlpha),
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = ringWidthPx)
                )
                if (!isOled) {
                    val hairline = 1.dp.toPx()
                    drawRoundRect(
                        color = colorScheme.primary.copy(alpha = 0.35f * ringAlpha),
                        topLeft = Offset(-ringInsetPx, thumbnailTopPx - ringInsetPx),
                        size = Size((widthPx + ringInsetPx * 2).coerceAtLeast(0f), (thumbHeightPx + ringInsetPx * 2).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(radius + hairline, radius + hairline),
                        style = Stroke(width = hairline)
                    )
                }
            }
        }
        .then(modifier)

    Column(modifier = cardModifier) {
        Spacer(Modifier.height(thumbnailTop))
        Box(
            modifier = Modifier
                .width(thumbWidth)
                .height(thumbHeight)
                .clip(thumbShape)
                .background(colorScheme.surfaceContainerHigh)
        ) {
            if (!isTab) {
                CardThumbnail(
                    video = video,
                    imageUrl = thumbnailUrl,
                    widthPx = with(density) { thumbWidth.roundToPx() },
                    heightPx = with(density) { thumbHeight.roundToPx() },
                    kind = kind,
                    onStackColor = if (needsStack) {
                        { color -> stackColor = Color(color) }
                    } else {
                        null
                    },
                    onReady = onImageReady,
                    modifier = Modifier.fillMaxSize(),
                    onDominantColor = if (needsDominant) {
                        val dominantCallback = onDominantColor
                        { color ->
                            dominantColor = color
                            if (focused) {
                                dominantCallback(color)
                            }
                        }
                    } else {
                        null
                    }
                )
            }

            if (showPreview && previewType != MainUIData.CARD_PREVIEW_DISABLED) {
                VideoCardPreview(
                    previewController = previewController,
                    video = video,
                    muted = previewType == MainUIData.CARD_PREVIEW_MUTED,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isTab) {
                val tabBg by animateColorAsState(
                    targetValue = if (focused) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "tabTileBg"
                )
                val tabFg = if (focused) colorScheme.onPrimaryContainer else colorScheme.onSurface
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(tabBg, MaterialTheme.shapes.largeIncreased)
                        .padding(dimenDp(R.dimen.tab_tile_padding))
                ) {
                    Image(
                        painter = painterResource(com.campsite1191.cove.ui.components.CoveIcons.forChannelTab(video.channelTab)),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(tabFg),
                        modifier = Modifier.size(dimenDp(R.dimen.tab_tile_icon))
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = video.title ?: "",
                        style = MaterialTheme.typography.titleSmall,
                        color = tabFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                if (!isChannel && !isTab && !badge.isNullOrEmpty()) {
                    val badgeBg = if (badgeHighlighted) colorScheme.error else colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
                    val badgeFg = if (badgeHighlighted) colorScheme.onError else colorScheme.onSurface
                    val liveDotAlpha = if (video.isLive && focused) {
                        val pulse = rememberInfiniteTransition(label = "liveDot")
                        pulse.animateFloat(
                            initialValue = 1f,
                            targetValue = 0.35f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(700, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "liveDotAlpha"
                        ).value
                    } else {
                        1f
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = dimenDp(R.dimen.duration_margin),
                                bottom = dimenDp(R.dimen.duration_margin)
                            )
                            .clip(CircleShape)
                            .background(badgeBg)
                            .then(
                                if (!badgeHighlighted) {
                                    Modifier.border(0.75.dp, colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .height(dimenDp(R.dimen.badge_height))
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (video.isLive) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(badgeFg.copy(alpha = liveDotAlpha))
                            )
                        } else if (isPlaylist) {
                            Image(
                                painter = painterResource(R.drawable.ic_playlist_play),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(badgeFg),
                                modifier = Modifier
                                    .padding(end = dimenDp(R.dimen.badge_padding_h))
                                    .size(dimenDp(R.dimen.badge_icon_size))
                            )
                        }
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMediumEmphasized.tabularNumerals(),
                            color = badgeFg
                        )
                    }
                }

                if (progress > 0f && kind == VideoCardKinds.KIND_VIDEO) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.75f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(colorScheme.primary)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(thumbnailTop))

        if (!isTab) {
            val horizontalAlignment = if (isChannel) Alignment.CenterHorizontally else Alignment.Start
            val textAlign = if (isChannel) TextAlign.Center else TextAlign.Start
            Column(
                modifier = Modifier
                    .width(thumbWidth)
                    .height(textAreaHeight)
                    .padding(
                        top = dimenDp(R.dimen.tile_title_top),
                        bottom = dimenDp(R.dimen.tile_title_bottom)
                    ),
                horizontalAlignment = horizontalAlignment
            ) {
                Text(
                    text = titleText,
                    style = if (focused) MaterialTheme.typography.titleSmallEmphasized else MaterialTheme.typography.titleSmall,
                    color = if (focused) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.90f),
                    textAlign = textAlign,
                    minLines = titleLines,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (marquee) {
                                Modifier.basicMarquee(velocity = 30.dp * titleScrollSpeed)
                            } else {
                                Modifier
                            }
                        )
                )

                val renderedLine1 = line1Text?.takeIf { it.isNotEmpty() }
                if (renderedLine1 != null) {
                    Text(
                        text = renderedLine1,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = textAlign,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = dimenDp(R.dimen.tile_meta_line_gap))
                    )
                }

                val label = meta.label
                val line2 = meta.line2
                if (!label.isNullOrEmpty() || !line2.isNullOrEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = dimenDp(R.dimen.tile_meta_line_gap))
                    ) {
                        if (!label.isNullOrEmpty()) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(colorScheme.surfaceContainerHigh)
                                    .padding(horizontal = dimenDp(R.dimen.badge_padding_h))
                            )
                            Spacer(Modifier.width(dimenDp(R.dimen.badge_padding_h)))
                        }
                        if (!line2.isNullOrEmpty()) {
                            Text(
                                text = line2,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCardPreview(
    previewController: CardPreviewController,
    video: Video,
    muted: Boolean,
    modifier: Modifier = Modifier
) {
    val videoId = video.videoId ?: return
    val lifecycleOwner = LocalLifecycleOwner.current
    val player by previewController.activePlayer.collectAsState()
    val activeVideoId by previewController.activeVideoId.collectAsState()

    LaunchedEffect(videoId, muted) {
        previewController.startPreview(video, muted)
    }

    DisposableEffect(videoId) {
        onDispose {
            previewController.stopPreview(videoId)
        }
    }

    DisposableEffect(lifecycleOwner, videoId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                previewController.releaseNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activePlayer = player
    if (activePlayer != null && activeVideoId == videoId) {
        val presentationState = rememberPresentationState(activePlayer)
        val previewAlpha by animateFloatAsState(
            targetValue = if (presentationState.coverSurface) 0f else 1f,
            animationSpec = tween(Theme.ANIM_PREVIEW_FADE_MS),
            label = "cardPreviewAlpha"
        )
        ContentFrame(
            player = activePlayer,
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Crop,
            modifier = modifier.alpha(previewAlpha)
        )
    }
}

private fun CharSequence?.toAnnotatedString(): AnnotatedString? {
    if (this == null) {
        return null
    }

    if (this !is Spanned) {
        return AnnotatedString(toString())
    }

    val builder = AnnotatedString.Builder(toString())
    val spans = getSpans(0, length, Any::class.java)

    for (span in spans) {
        val start = getSpanStart(span)
        val end = getSpanEnd(span)

        if (start < 0 || end <= start) {
            continue
        }

        when (span) {
            is ForegroundColorSpan -> builder.addStyle(
                SpanStyle(color = Color(span.foregroundColor)),
                start.coerceAtMost(length),
                end.coerceAtMost(length)
            )

            is StyleSpan -> if (span.style and Typeface.BOLD != 0) {
                builder.addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold),
                    start.coerceAtMost(length),
                    end.coerceAtMost(length)
                )
            }
        }
    }

    return builder.toAnnotatedString()
}

private fun withMarks(marks: CharSequence?, line: CharSequence?): CharSequence? {
    if (TextUtils.isEmpty(marks)) {
        return line
    }

    return if (TextUtils.isEmpty(line)) marks else TextUtils.concat(marks, " ${Video.TERTIARY_TEXT_DELIM} ", line)
}
