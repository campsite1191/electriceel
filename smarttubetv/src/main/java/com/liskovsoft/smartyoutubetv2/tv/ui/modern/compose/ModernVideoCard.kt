package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController
import com.liskovsoft.smartyoutubetv2.common.misc.ScreensaverManager
import com.liskovsoft.smartyoutubetv2.common.misc.Skins
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.CardMetadata
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernVideoCard as LegacyCard
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.embedplayer.EmbedPlayerView
import kotlinx.coroutines.delay

private const val PREVIEW_START_DELAY_MS = 2_000L
private const val PREVIEW_STOP_DELAY_MS = 500L

/**
 * One modern tile (video, playlist, channel or channel tab) drawn in Compose. Sizes, colors, typography,
 * badges, focus ring, playlist stack, inline preview and focus prefetch follow the XML/View card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ModernCard(
    video: Video,
    thumbWidth: Dp,
    thumbHeight: Dp,
    textAreaHeight: Dp,
    revision: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onImageReady: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val palette = rememberModernPalette()
    val resources = context.resources
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
    val kind = LegacyCard.kindOf(video)
    val isChannel = kind == LegacyCard.KIND_CHANNEL
    val isTab = kind == LegacyCard.KIND_TAB
    val isPlaylist = kind == LegacyCard.KIND_PLAYLIST

    val mainUiData = remember(context) { MainUIData.instance(context) }
    val multilineTitle = mainUiData.isCardMultilineTitleEnabled()
    val titleAutoScroll = mainUiData.isCardTextAutoScrollEnabled()
    val roundedCorners = mainUiData.isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
    val previewType = mainUiData.getCardPreviewType()
    val thumbQuality = mainUiData.getThumbQuality()

    val titleLines = if (isChannel || !multilineTitle) 1 else 2
    var focused by remember { mutableStateOf(false) }
    var stackColor by remember(video) { mutableStateOf(palette.surface20) }
    var showPreview by remember(video) { mutableStateOf(false) }
    var wasFocused by remember(video) { mutableStateOf(false) }

    val ringAlpha by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(ModernTheme.ANIM_FAST_MS, easing = LinearEasing),
        label = "cardFocusRing",
    )

    val ringWidthPx = resources.getDimension(R.dimen.modern_focus_ring_width)
    val ringInsetPx = resources.getDimension(R.dimen.modern_focus_ring_inset)
    val ringRadiusPx = resources.getDimension(R.dimen.modern_focus_ring_radius)
    val stackInsetPx = resources.getDimension(R.dimen.modern_stack_inset)
    val stackHeightPx = resources.getDimension(R.dimen.modern_stack_height)
    val stackGapPx = resources.getDimension(R.dimen.modern_stack_gap)
    val thumbRadiusPx = resources.getDimension(R.dimen.modern_tile_thumb_radius)
    val effectiveThumbRadius = if (roundedCorners) thumbRadiusPx else 0f
    val effectiveRingRadius = if (roundedCorners) ringRadiusPx else ringWidthPx
    val thumbShape = if (isChannel) CircleShape else RoundedCornerShape(with(density) { effectiveThumbRadius.toDp() })

    val thumbnailUrl = remember(video.videoId, video.cardImageUrl, video.altCardImageUrl, thumbQuality) {
        ClickbaitRemover.updateThumbnail(video, thumbQuality)
    }

    val titleText = remember(context, video.title, video.aiMarkList, kind, revision) {
        if (isChannel && video.aiMarkList != -1) {
            VideoCardPresenter.addMark(
                context,
                video.title,
                R.string.aislist_mark,
                AiSListFilterData.instance(context).getMarkColor(video.aiMarkList),
                false,
            ).toAnnotatedString() ?: AnnotatedString("")
        } else {
            AnnotatedString(video.title ?: "")
        }
    }
    val meta = remember(video, revision) { CardMetadata.parse(VideoCardPresenter.getSecondTitle(video)) }
    val line1Text = remember(context, video, meta, revision) {
        val marks = VideoCardPresenter.getMarks(context, video, false)
        withMarks(marks, meta.line1).toAnnotatedString()
    }
    val badge = remember(context, video, revision) {
        if (video.isShorts && !video.hasNewContent && !video.isLive) video.badge
        else VideoCardPresenter.getBadgeText(context, video)
    }
    val badgeHighlighted = remember(video, revision) { VideoCardPresenter.isBadgeHighlighted(video) }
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
                if (Skins.getTraits().prefetchesFocusedVideo()) {
                    VideoLoaderController.prefetchFocused(video)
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

    val marquee = focused && titleAutoScroll && titleLines == 1 && !isTab && !ScreensaverManager.isDimmed()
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
            onLongClick = onLongClick,
        )
        .drawWithContent {
            val thumbHeightPx = thumbHeight.toPx()
            val widthPx = size.width

            if (isPlaylist) {
                val inset = stackInsetPx
                val stackBottom = -stackGapPx
                val stackTop = stackBottom - stackHeightPx
                drawRoundRect(
                    color = stackColor,
                    topLeft = Offset(inset, stackTop),
                    size = Size((widthPx - inset * 2).coerceAtLeast(0f), stackHeightPx),
                    cornerRadius = CornerRadius(stackHeightPx / 2f, stackHeightPx / 2f),
                )
            }

            drawContent()

            if (ringAlpha > 0f) {
                val half = ringWidthPx / 2f
                val left = -ringInsetPx + half
                val top = -ringInsetPx + half
                val right = widthPx + ringInsetPx - half
                val bottom = thumbHeightPx + ringInsetPx - half
                val radius = if (isChannel) (right - left) / 2f else (effectiveRingRadius - half).coerceAtLeast(0f)
                drawRoundRect(
                    color = palette.focusRing.copy(alpha = ringAlpha),
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = ringWidthPx),
                )
            }
        }
        .then(modifier)

    Column(modifier = cardModifier) {
        Box(
            modifier = Modifier
                .width(thumbWidth)
                .height(thumbHeight)
                .clip(thumbShape)
                .background(palette.thumbPlaceholder),
        ) {
            if (!isTab) {
                AndroidView(
                    factory = { ctx -> ModernThumbnailView(ctx) },
                    update = { view ->
                        view.bind(
                            video = video,
                            imageUrl = thumbnailUrl,
                            widthPx = with(density) { thumbWidth.roundToPx() },
                            heightPx = with(density) { thumbHeight.roundToPx() },
                            kind = kind,
                            onStackColor = { color -> stackColor = Color(color) },
                            onReady = onImageReady,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (showPreview && previewType != MainUIData.CARD_PREVIEW_DISABLED) {
                ModernCardPreview(
                    video = video,
                    muted = previewType == MainUIData.CARD_PREVIEW_MUTED,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (isTab) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(dimenDp(R.dimen.modern_tab_tile_padding)),
                ) {
                    Image(
                        painter = painterResource(com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons.forChannelTab(video.channelTab)),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.primary),
                        modifier = Modifier.size(dimenDp(R.dimen.modern_tab_tile_icon)),
                    )
                    Spacer(Modifier.weight(1f))
                    BasicText(
                        text = video.title ?: "",
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            color = palette.primary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                if (!isChannel && !isTab && !badge.isNullOrEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = dimenDp(R.dimen.modern_duration_margin),
                                bottom = dimenDp(R.dimen.modern_duration_margin),
                            )
                            .clip(RoundedCornerShape(dimenDp(R.dimen.modern_badge_radius)))
                            .background(if (badgeHighlighted) palette.liveBadge else palette.durationBadge)
                            .height(dimenDp(R.dimen.modern_badge_height))
                            .padding(horizontal = dimenDp(R.dimen.modern_badge_padding_h)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isPlaylist) {
                            Image(
                                painter = painterResource(R.drawable.modern_ic_playlist_play),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier
                                    .padding(end = dimenDp(R.dimen.modern_badge_padding_h))
                                    .size(dimenDp(R.dimen.modern_badge_icon_size)),
                            )
                        }
                        BasicText(
                            text = badge,
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            ),
                        )
                    }
                }

                if (progress > 0f && kind == LegacyCard.KIND_VIDEO) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(dimenDp(R.dimen.modern_resume_bar_height))
                            .background(palette.surface30),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(palette.accent),
                        )
                    }
                }
            }
        }

        if (!isTab) {
            val horizontalAlignment = if (isChannel) Alignment.CenterHorizontally else Alignment.Start
            val textAlign = if (isChannel) TextAlign.Center else TextAlign.Start
            Column(
                modifier = Modifier
                    .width(thumbWidth)
                    .height(textAreaHeight)
                    .padding(
                        top = dimenDp(R.dimen.modern_tile_title_top),
                        bottom = dimenDp(R.dimen.modern_tile_title_bottom),
                    ),
                horizontalAlignment = horizontalAlignment,
            ) {
                BasicText(
                    text = titleText,
                    style = TextStyle(
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        color = palette.primary,
                        textAlign = textAlign,
                    ),
                    minLines = titleLines,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (marquee) Modifier.basicMarquee() else Modifier),
                )

                val renderedLine1 = line1Text?.takeIf { it.isNotEmpty() }
                if (renderedLine1 != null) {
                    BasicText(
                        text = renderedLine1,
                        style = TextStyle(
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontFamily = FontFamily.SansSerif,
                            color = palette.secondary,
                            textAlign = textAlign,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = dimenDp(R.dimen.modern_tile_meta_line_gap)),
                    )
                }

                val label = meta.label
                val line2 = meta.line2
                if (!label.isNullOrEmpty() || !line2.isNullOrEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = dimenDp(R.dimen.modern_tile_meta_line_gap)),
                    ) {
                        if (!label.isNullOrEmpty()) {
                            BasicText(
                                text = label,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.secondary,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(dimenDp(R.dimen.modern_badge_radius)))
                                    .background(palette.surface10)
                                    .padding(horizontal = dimenDp(R.dimen.modern_badge_padding_h)),
                            )
                            Spacer(Modifier.width(dimenDp(R.dimen.modern_badge_padding_h)))
                        }
                        if (!line2.isNullOrEmpty()) {
                            BasicText(
                                text = line2,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    fontFamily = FontFamily.SansSerif,
                                    color = palette.secondary,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernCardPreview(video: Video, muted: Boolean, modifier: Modifier = Modifier) {
    val playerRef = remember { mutableStateOf<EmbedPlayerView?>(null) }

    DisposableEffect(video, muted) {
        onDispose {
            val player = playerRef.value
            playerRef.value = null
            if (player != null) {
                player.setMute(true)
                player.fadeOut(ModernTheme.ANIM_FAST_MS.toLong())
                Handler(Looper.getMainLooper()).postDelayed({ player.finish() }, PREVIEW_STOP_DELAY_MS)
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            EmbedPlayerView(ctx).apply {
                setQuality(EmbedPlayerView.QUALITY_NORMAL)
                setUseController(false)
                setMute(muted)
                setBackgroundColor(android.graphics.Color.BLACK)
                setFadeIn(ModernTheme.ANIM_PREVIEW_FADE_MS.toLong(), ModernTheme.previewFadeInterpolator())
            }.also { playerRef.value = it }
        },
        update = { view ->
            if (view.tag != video.videoId) {
                view.tag = video.videoId
                view.openVideo(video)
            }
        },
        modifier = modifier,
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
                end.coerceAtMost(length),
            )
            is StyleSpan -> if (span.style and Typeface.BOLD != 0) {
                builder.addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold),
                    start.coerceAtMost(length),
                    end.coerceAtMost(length),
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
