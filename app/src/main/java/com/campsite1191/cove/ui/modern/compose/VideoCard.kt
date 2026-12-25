@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.modern.compose

import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.viewinterop.AndroidView
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.controllers.VideoLoaderController
import com.campsite1191.cove.ui.modern.common.Theme
import com.campsite1191.cove.ui.modern.widgets.CardMetadata
import com.campsite1191.cove.ui.modern.widgets.VideoCardView as LegacyCard
import com.campsite1191.cove.ui.widgets.embedplayer.EmbedPlayerView
import com.campsite1191.cove.util.ClickbaitRemover
import kotlinx.coroutines.delay

private const val PREVIEW_START_DELAY_MS = 2_000L
private const val PREVIEW_STOP_DELAY_MS = 500L
private const val FOCUSED_CARD_SCALE = 1.03f

/**
 * One modern tile (video, playlist, channel or channel tab) drawn in Compose. Sizes, colors, typography,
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
    scaleOnFocus: Boolean = true,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onImageReady: (() -> Unit)? = null,
    thumbnailSlotHeight: Dp = thumbHeight
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val resources = context.resources
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
    val kind = LegacyCard.kindOf(video)
    val isChannel = kind == LegacyCard.KIND_CHANNEL
    val isTab = kind == LegacyCard.KIND_TAB
    val isPlaylist = kind == LegacyCard.KIND_PLAYLIST

    val mainUiData = remember(context) { MainUIDataEntryPoint.from(context) }
    val titleAutoScroll = mainUiData.isCardTextAutoScrollEnabled
    val titleScrollSpeed = mainUiData.cardTextScrollSpeed
    val roundedCorners = mainUiData.isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
    val previewType = mainUiData.cardPreviewType
    val thumbQuality = mainUiData.thumbQuality
    val thumbnailTop = (thumbnailSlotHeight - thumbHeight).coerceAtLeast(0.dp) / 2

    val titleLines = 1
    var focused by remember { mutableStateOf(false) }
    var stackColor by remember(video) { mutableStateOf(colorScheme.surfaceContainerHighest) }
    var showPreview by remember(video) { mutableStateOf(false) }
    var wasFocused by remember(video) { mutableStateOf(false) }
    val channelShape = MaterialShapes.Circle.toShape()

    val ringAlpha by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "cardFocusRing"
    )
    val focusScale by animateFloatAsState(
        targetValue = if (focused && scaleOnFocus) FOCUSED_CARD_SCALE else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "cardFocusScale"
    )

    val stackInset = dimenDp(R.dimen.stack_inset)
    val stackHeight = dimenDp(R.dimen.stack_height)
    val stackGap = dimenDp(R.dimen.stack_gap)
    val ringInset = dimenDp(R.dimen.focus_ring_inset)
    val ringWidth = dimenDp(R.dimen.focus_ring_width)
    val ringShape = if (isChannel) CircleShape else RoundedCornerShape(dimenDp(R.dimen.focus_ring_radius))
    val thumbShape = when {
        isChannel -> channelShape
        !roundedCorners -> RectangleShape
        else -> MaterialTheme.shapes.medium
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
        if (focused && kind == LegacyCard.KIND_VIDEO && !video.videoId.isNullOrEmpty()) {
            wasFocused = true
            if (previewType != MainUIData.CARD_PREVIEW_DISABLED) {
                delay(PREVIEW_START_DELAY_MS)
                if (EmbedPlayerView.canOpen(context)) {
                    showPreview = true
                }
            } else {
                delay(VideoLoaderController.FOCUS_PREFETCH_DWELL_MS)
                VideoLoaderController.prefetchFocused(video)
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
            onFocusChanged(state.isFocused)
        }
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                showPreview = false
                onClick()
            },
            onLongClick = onLongClick
        )
        .graphicsLayer {
            scaleX = focusScale
            scaleY = focusScale
        }
        .then(modifier)

    Column(modifier = cardModifier) {
        Spacer(Modifier.height(thumbnailTop))
        Box(Modifier.width(thumbWidth).height(thumbHeight)) {
            if (isPlaylist) {
                Box(
                    modifier = Modifier
                        .absoluteOffset(x = stackInset, y = -(stackGap + stackHeight))
                        .width((thumbWidth - stackInset * 2).coerceAtLeast(0.dp))
                        .height(stackHeight)
                        .background(stackColor, RoundedCornerShape(50))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                        onStackColor = { color -> stackColor = Color(color) },
                        onReady = onImageReady,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (showPreview && previewType != MainUIData.CARD_PREVIEW_DISABLED) {
                    VideoCardPreview(
                        video = video,
                        muted = previewType == MainUIData.CARD_PREVIEW_MUTED,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isTab) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(dimenDp(R.dimen.tab_tile_padding))
                    ) {
                        Image(
                            painter = painterResource(com.campsite1191.cove.ui.modern.common.CoveIcons.forChannelTab(video.channelTab)),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colorScheme.onSurface),
                            modifier = Modifier.size(dimenDp(R.dimen.tab_tile_icon))
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = video.title ?: "",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    if (!isChannel && !isTab && !badge.isNullOrEmpty()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = dimenDp(R.dimen.duration_margin),
                                    bottom = dimenDp(R.dimen.duration_margin)
                                )
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(if (badgeHighlighted) colorScheme.error else colorScheme.scrim.copy(alpha = 0.6f))
                                .height(dimenDp(R.dimen.badge_height))
                                .padding(horizontal = dimenDp(R.dimen.badge_padding_h)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isPlaylist) {
                                Image(
                                    painter = painterResource(R.drawable.ic_playlist_play),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(colorScheme.onError),
                                    modifier = Modifier
                                        .padding(end = dimenDp(R.dimen.badge_padding_h))
                                        .size(dimenDp(R.dimen.badge_icon_size))
                                )
                            }
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = colorScheme.onError
                            )
                        }
                    }

                    if (progress > 0f && kind == LegacyCard.KIND_VIDEO) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(dimenDp(R.dimen.resume_bar_height)),
                            color = colorScheme.primary,
                            trackColor = colorScheme.outline,
                            strokeCap = StrokeCap.Butt,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    }
                }
            }

            if (ringAlpha > 0f) {
                // The card ring is thumbnail-only and extends outside the tile: TV Material Card's border wraps the card inside its bounds.
                Box(
                    modifier = Modifier
                        .absoluteOffset(x = -ringInset, y = -ringInset)
                        .width(thumbWidth + ringInset * 2)
                        .height(thumbHeight + ringInset * 2)
                        .border(
                            border = BorderStroke(ringWidth, colorScheme.inverseSurface.copy(alpha = ringAlpha)),
                            shape = ringShape
                        )
                )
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
                    style = MaterialTheme.typography.titleSmall,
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
private fun VideoCardPreview(video: Video, muted: Boolean, modifier: Modifier = Modifier) {
    val playerRef = remember { mutableStateOf<EmbedPlayerView?>(null) }

    DisposableEffect(video, muted) {
        onDispose {
            val player = playerRef.value
            playerRef.value = null
            if (player != null) {
                player.updateMute(true)
                player.fadeOut(Theme.ANIM_FAST_MS.toLong())
                Handler.createAsync(Looper.getMainLooper()).postDelayed({ player.finish() }, PREVIEW_STOP_DELAY_MS)
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            EmbedPlayerView(ctx).apply {
                updateQuality(EmbedPlayerView.QUALITY_NORMAL)
                setUseController(false)
                updateMute(muted)
                setBackgroundColor(android.graphics.Color.BLACK)
                setFadeIn(Theme.ANIM_PREVIEW_FADE_MS.toLong(), Theme.previewFadeInterpolator())
            }.also { playerRef.value = it }
        },
        update = { view ->
            if (view.tag != video.videoId) {
                view.tag = video.videoId
                view.openVideo(video)
            }
        },
        modifier = modifier
    )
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
