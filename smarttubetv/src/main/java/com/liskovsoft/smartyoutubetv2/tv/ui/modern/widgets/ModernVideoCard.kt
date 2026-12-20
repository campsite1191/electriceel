package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTiles
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.embedplayer.EmbedPlayerView
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tile of a video, a playlist, a channel or a tab of a channel's page.<br></br>
 * Rounded thumbnail (circle for channels) with duration badge and resume bar, title and two metadata lines.
 * A tab is YouTube's tile: its icon and its name in it, nothing below.
 * The focus ring and the playlist stack are drawn outside of the thumbnail bounds.
 */
class ModernVideoCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** A dark edge under the light ring: on a bright thumbnail the ring alone would vanish. */
    private val ringHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val stackPath = Path()
    private var ringInset = 0f
    private var ringRadius = 0f
    private var thumbRadius = 0f
    private var ringAlpha = 0f
    private var ringAnimator: ValueAnimator? = null
    private lateinit var thumbFrame: FrameLayout
    private lateinit var thumb: ImageView
    private lateinit var durationBox: View
    private lateinit var durationIcon: ImageView
    private lateinit var duration: TextView
    private lateinit var resume: View
    private lateinit var resumeProgress: View
    private val titleClip = Rect()
    private lateinit var titleView: TextView
    private lateinit var line1: TextView
    private lateinit var line2Container: LinearLayout
    private lateinit var label: TextView
    private lateinit var line2: TextView
    private lateinit var tab: View
    private lateinit var tabIcon: ImageView
    private lateinit var tabTitle: TextView
    private var primaryColor = 0
    private var secondaryColor = 0
    private var titleBottom = 0
    private var meta: CardMetadata? = null
    private var progress = 0f
    private var cardKind = KIND_VIDEO
    private var channelSize = 0
    private var tabWidth = 0
    private var tabHeight = 0
    private var videoItem: Video? = null
    private var previewType = MainUIData.CARD_PREVIEW_DISABLED
    private var multilineTitle = true
    private var titleAutoScroll = false
    private var previewPlayer: EmbedPlayerView? = null
    private val startPreview = Runnable { startPreview() }
    private val prefetch = Runnable { prefetch() }
    private var thumbSizeListener: OnThumbSizeChangedListener? = null

    /**
     * The host sizes the card (see ModernRowsView/ModernGridView): its image is to be loaded at the new size, e.g. the bigger
     * one of a shelf that takes the focus.
     */
    fun interface OnThumbSizeChangedListener {
        fun onThumbSizeChanged()
    }

    override fun onFinishInflate() {
        super.onFinishInflate()

        setWillNotDraw(false)

        thumbFrame = findViewById(R.id.modern_card_thumb_frame)
        thumb = findViewById(R.id.modern_card_thumb)
        durationBox = findViewById(R.id.modern_card_duration_box)
        durationIcon = findViewById(R.id.modern_card_duration_icon)
        duration = findViewById(R.id.modern_card_duration)
        resume = findViewById(R.id.modern_card_resume)
        resumeProgress = findViewById(R.id.modern_card_resume_progress)
        resumeProgress.setBackgroundColor(ModernColorScheme.accent(context))
        titleView = findViewById(R.id.modern_card_title)
        line1 = findViewById(R.id.modern_card_line1)
        line2Container = findViewById(R.id.modern_card_line2_container)
        label = findViewById(R.id.modern_card_label)
        line2 = findViewById(R.id.modern_card_line2)
        tab = findViewById(R.id.modern_card_tab)
        tabIcon = findViewById(R.id.modern_card_tab_icon)
        tabTitle = findViewById(R.id.modern_card_tab_title)

        primaryColor = ModernColorScheme.textPrimary(context)
        secondaryColor = ModernColorScheme.textSecondary(context)
        titleBottom = resources.getDimensionPixelSize(R.dimen.modern_tile_title_bottom)

        ringPaint.style = Paint.Style.STROKE
        ringPaint.strokeWidth = resources.getDimension(R.dimen.modern_focus_ring_width)
        ringPaint.color = ModernColorScheme.focusRing(context)
        ringHaloPaint.style = Paint.Style.STROKE
        ringHaloPaint.strokeWidth = ringPaint.strokeWidth + 2 * resources.getDimension(R.dimen.modern_focus_ring_halo)
        ringHaloPaint.color = ContextCompat.getColor(context, R.color.modern_focus_ring_halo)
        ringInset = resources.getDimension(R.dimen.modern_focus_ring_inset)
        ringRadius = resources.getDimension(R.dimen.modern_focus_ring_radius)
        thumbRadius = resources.getDimension(R.dimen.modern_tile_thumb_radius)
        channelSize = ModernTiles.size(context, R.dimen.modern_channel_tile_size)
        tabWidth = ModernTiles.size(context, R.dimen.modern_tab_tile_width)
        tabHeight = ModernTiles.size(context, R.dimen.modern_tab_tile_height)
        stackPaint.color = ModernColorScheme.surface20(context)

        // The marquee view adds its own vertical padding: keep the measured title layout
        titleView.setPadding(0, 0, 0, titleBottom)

        applyLineHeight(titleView, resources.getDimensionPixelSize(R.dimen.modern_tile_title_line_height))
        clipThumbnail()
    }

    val thumbView: ImageView
        get() = thumb

    val kind: Int
        get() = cardKind

    /**
     * Inline preview of the focused video (SmartTube "card preview" setting).
     */
    fun setPreviewType(previewType: Int) {
        this.previewType = previewType
    }

    /**
     * Card text settings: title on two lines (like the reference) or one,
     * a one line title that doesn't fit scrolls while the card has the focus (at the card text scroll speed).
     */
    fun setTitleOptions(multiline: Boolean, autoScroll: Boolean, scrollSpeed: Float) {
        multilineTitle = multiline
        titleAutoScroll = autoScroll
        ViewUtil.setTextScrollSpeed(titleView, scrollSpeed) // card text scroll speed setting
    }

    /**
     * UI tweak setting: square thumbnails (and focus ring) when rounded corners are off.
     */
    fun setRoundedCorners(rounded: Boolean) {
        val thumbRadius = if (rounded) resources.getDimension(R.dimen.modern_tile_thumb_radius) else 0f
        val ringRadius = if (rounded) resources.getDimension(R.dimen.modern_focus_ring_radius) else resources.getDimension(R.dimen.modern_focus_ring_width)

        if (thumbRadius != this.thumbRadius) {
            this.thumbRadius = thumbRadius
            this.ringRadius = ringRadius
            invalidateThumbOutline()
            invalidate()
        }
    }

    fun bind(video: Video) {
        stopPreview(true)
        videoItem = video
        cardKind = kindOf(video)
        // As the classic channel cards: the "AI" marker before the name of a listed channel
        titleView.text = if (cardKind == KIND_CHANNEL && video.aiMarkList != -1) {
            VideoCardPresenter.addMark(
                context, video.getTitle(), com.liskovsoft.smartyoutubetv2.common.R.string.aislist_mark,
                AiSListFilterData.instance(context).getMarkColor(video.aiMarkList), false
            )
        } else {
            video.getTitle()
        }

        // As the classic cards: the second title shortened for a short, the markers of Hide or mark content before it
        val meta = CardMetadata.parse(VideoCardPresenter.getSecondTitle(video))
        this.meta = meta
        setTextOrHide(label, meta.label)
        setTextOrHide(line2, meta.line2)
        line2Container.visibility = if (meta.label == null && meta.line2 == null) View.GONE else View.VISIBLE
        applyTextPadding()
        // The first line with the markers
        applyTextState(true)

        // The badges of the classic cards: new content, live, else the duration. No "SHORTS" one: a short is known by its shape
        duration.text = if (video.isShorts && !video.hasNewContent && !video.isLive) video.badge
        else VideoCardPresenter.getBadgeText(context, video)

        if (VideoCardPresenter.isBadgeHighlighted(video)) {
            durationBox.background = ModernColorScheme.liveBackground(context)
        } else {
            durationBox.setBackgroundResource(R.drawable.modern_duration_bg)
        }
        durationIcon.visibility = if (cardKind == KIND_PLAYLIST) View.VISIBLE else View.GONE
        durationBox.visibility = if (cardKind == KIND_CHANNEL || TextUtils.isEmpty(duration.text)) View.GONE else View.VISIBLE

        // Count progress that very close to zero. E.g. when user closed video immediately.
        progress = if (video.percentWatched <= 0) 0f else max(video.percentWatched, 1f) / 100f
        resume.visibility = if (progress > 0 && cardKind == KIND_VIDEO) View.VISIBLE else View.GONE

        val gravity = if (cardKind == KIND_CHANNEL) Gravity.CENTER_HORIZONTAL else Gravity.START
        titleView.gravity = gravity
        line1.gravity = gravity or Gravity.CENTER_VERTICAL
        line2Container.gravity = gravity or Gravity.CENTER_VERTICAL
        // The text at the start of the card whatever its own direction (the right in a right-to-left language), as on the
        // classic cards: a gravity alone aligns an English title to the left in Arabic
        val alignment = if (cardKind == KIND_CHANNEL) View.TEXT_ALIGNMENT_CENTER else View.TEXT_ALIGNMENT_VIEW_START
        titleView.textAlignment = alignment
        line1.textAlignment = alignment
        setTitleScrolling(false)
        bindTab(video)

        stackPaint.color = ModernColorScheme.surface20(context)
        invalidateThumbOutline()
        updateResumeProgress()
        invalidate()
    }

    /**
     * A tab of a channel's page: its icon and its name in the tile, no text below (a recycled card of another kind has it again).
     */
    private fun bindTab(video: Video) {
        val isTab = cardKind == KIND_TAB
        tab.visibility = if (isTab) View.VISIBLE else View.GONE
        titleView.visibility = if (isTab) View.GONE else View.VISIBLE

        if (!isTab) {
            return
        }

        line1.visibility = View.GONE
        line2Container.visibility = View.GONE
        tabIcon.setImageResource(ModernIcons.forChannelTab(video.channelTab))
        tabTitle.text = video.getTitle()
    }

    /**
     * Playlist stack color (derived from the thumbnail).
     */
    fun setStackColor(color: Int) {
        stackPaint.color = color
        invalidate()
    }

    /**
     * Card size depends on the focus state of its shelf. Channels and tabs keep a fixed size.
     */
    fun setThumbSize(width: Int, height: Int) {
        var width = width
        var height = height

        if (cardKind == KIND_CHANNEL) {
            width = channelSize
            height = channelSize
        } else if (cardKind == KIND_TAB) {
            width = tabWidth
            height = tabHeight
        }

        val changed = thumbFrame.layoutParams.width != width || thumbFrame.layoutParams.height != height

        setSize(thumbFrame, width, -1)
        setSize(titleView, width, -1)
        setSize(line1, width, -1)
        setSize(line2Container, width, -1)
        updateResumeProgress()

        if (changed) {
            thumbSizeListener?.onThumbSizeChanged()
        }
    }

    fun setOnThumbSizeChangedListener(listener: OnThumbSizeChangedListener?) {
        thumbSizeListener = listener
    }

    val video: Video?
        get() = videoItem

    private fun titleLines(): Int {
        return if (cardKind == KIND_CHANNEL || !multilineTitle) 1 else 2
    }

    /**
     * A one line title scrolls while the card has the focus (card text auto scroll setting).
     * Not under the dim of an idle screen (see onDimChanged).
     */
    private fun setTitleScrolling(scroll: Boolean) {
        val marquee = scroll && titleAutoScroll && titleLines() == 1

        if (marquee) {
            titleView.isSingleLine = true
            titleView.ellipsize = TextUtils.TruncateAt.MARQUEE
            titleView.marqueeRepeatLimit = -1
            titleView.isSelected = true
        } else {
            titleView.isSelected = false
            titleView.isSingleLine = false
            titleView.maxLines = titleLines()
            // A one-line title keeps the two-line height: the metadata of every card sits on the same baseline
            titleView.minLines = titleLines()
            titleView.ellipsize = TextUtils.TruncateAt.END
        }
    }

    val thumbWidth: Int
        get() = thumbFrame.layoutParams.width

    val thumbHeight: Int
        get() = thumbFrame.layoutParams.height

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, @Nullable previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)

        applyTextState(false)
        invalidate() // the text area
        animateRing(if (gainFocus) 1f else 0f)
        // A tab has its name in the tile, the title below is hidden
        setTitleScrolling(gainFocus && cardKind != KIND_TAB)

        if (gainFocus) {
            val video = videoItem
            if (cardKind == KIND_VIDEO && video != null && video.videoId != null) {
                if (previewType != MainUIData.CARD_PREVIEW_DISABLED) {
                    Utils.postDelayed(startPreview, PREVIEW_START_DELAY_MS)
                } else {
                    // The inline preview loads the video itself
                    Utils.postDelayed(prefetch, VideoLoaderController.FOCUS_PREFETCH_DWELL_MS)
                }
            }
        } else {
            Utils.removeCallbacks(prefetch)
            VideoLoaderController.onFocusLeft(videoItem)
            stopPreview(false)
        }
    }

    override fun performClick(): Boolean {
        Utils.removeCallbacks(prefetch)
        stopPreview(true)
        return super.performClick()
    }

    override fun onDetachedFromWindow() {
        Utils.removeCallbacks(prefetch)
        stopPreview(true)
        super.onDetachedFromWindow()
    }

    /**
     * As the classic cards (see ComplexImageView): Home, a dialog or another app stops the preview. The card keeps its focus
     * then, and the preview doesn't start again when the window gets it back.
     */
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)

        if (!hasWindowFocus) {
            stopPreview(false)
        }
    }

    /**
     * The focus rests on the video: its formats are fetched ahead, so it opens without waiting for them (see
     * VideoLoaderController#prefetchFocused)
     */
    private fun prefetch() {
        val video = videoItem
        if (video != null && (hasFocus() || isFocused)) {
            VideoLoaderController.prefetchFocused(video)
        }
    }

    private fun startPreview() {
        // The card keeps its focus on Home: the window's is needed too.
        // In the player the fullscreen video plays: no preview, the thumbnail stays (not a black player).
        val video = videoItem
        if (video == null || (!hasFocus() && !isFocused) || !hasWindowFocus() || !EmbedPlayerView.canOpen(context)) {
            return
        }

        var previewPlayer = previewPlayer
        if (previewPlayer == null) {
            previewPlayer = EmbedPlayerView(context)
            previewPlayer.setQuality(EmbedPlayerView.QUALITY_NORMAL)
            previewPlayer.setUseController(false)
            previewPlayer.setMute(previewType == MainUIData.CARD_PREVIEW_MUTED)
            previewPlayer.setBackgroundColor(Color.BLACK)
            // Fades in once its video shows, over the thumbnail till then
            previewPlayer.setFadeIn(ModernTheme.ANIM_PREVIEW_FADE_MS.toLong(), ModernTheme.previewFadeInterpolator())
            // Below the duration badge and the resume bar
            thumbFrame.addView(previewPlayer, 1, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            this.previewPlayer = previewPlayer
        }

        previewPlayer.openVideo(video)
    }

    private fun stopPreview(immediately: Boolean) {
        Utils.removeCallbacks(startPreview)
        val player = previewPlayer ?: return
        previewPlayer = null

        if (immediately) {
            player.finish()
            thumbFrame.removeView(player)
        } else {
            player.setMute(true)
            player.fadeOut(ModernTheme.ANIM_FAST_MS.toLong())
            Utils.postDelayed({
                player.finish()
                thumbFrame.removeView(player)
            }, PREVIEW_STOP_DELAY_MS)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)

        // A scrolling title draws its text moved: never past its text area (the card doesn't clip its children), so in the
        // box it stays off the edges by the padding
        val left = titleView.paddingLeft
        val right = titleView.width - titleView.paddingRight

        if (titleClip.left != left || titleClip.right != right || titleClip.height() != titleView.height) {
            titleClip.set(left, 0, right, titleView.height)
            titleView.clipBounds = titleClip
        }
    }

    private fun applyTextPadding() {
        titleView.setPadding(0, 0, 0, titleBottom)
        line1.setPadding(0, 0, 0, 0)
        line2Container.setPadding(0, 0, 0, 0)
    }

    /**
     * The titles keep the primary color without the focus: only the ring and the row growth show it. The metadata stays
     * secondary. The markers have one shade: set once.
     */
    private fun applyTextState(bound: Boolean) {
        titleView.setTextColor(primaryColor)
        line1.setTextColor(secondaryColor)
        line2.setTextColor(secondaryColor)
        label.setTextColor(secondaryColor)
        label.setBackgroundResource(R.drawable.modern_badge_bg)
        // A tab: its name and its icon as the title of the other tiles
        val tabColor = primaryColor
        tabTitle.setTextColor(tabColor)
        tabIcon.imageTintList = ColorStateList.valueOf(tabColor)

        val video = videoItem
        val meta = meta
        if (video != null && meta != null && bound) {
            val marks = VideoCardPresenter.getMarks(context, video, false)
            setTextOrHide(line1, withMarks(marks, meta.line1))
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)

        val left = thumbFrame.left.toFloat()
        val top = thumbFrame.top.toFloat()
        val right = thumbFrame.right.toFloat()
        // Around the thumbnail
        val bottom = thumbFrame.bottom.toFloat()

        if (cardKind == KIND_PLAYLIST) {
            drawStack(canvas, left, top, right)
        }

        if (ringAlpha <= 0) {
            return
        }

        val halfStroke = ringPaint.strokeWidth / 2
        rect.set(left - ringInset + halfStroke, top - ringInset + halfStroke,
            right + ringInset - halfStroke, bottom + ringInset - halfStroke)
        ringPaint.alpha = (ringAlpha * 255).roundToInt()
        ringHaloPaint.alpha = (ringAlpha * 255).roundToInt()
        val radius = if (cardKind == KIND_CHANNEL) rect.width() / 2 else ringRadius - halfStroke
        canvas.drawRoundRect(rect, radius, radius, ringHaloPaint)
        canvas.drawRoundRect(rect, radius, radius, ringPaint)
    }

    private fun drawStack(canvas: Canvas, left: Float, top: Float, right: Float) {
        val inset = resources.getDimension(R.dimen.modern_stack_inset)
        val height = resources.getDimension(R.dimen.modern_stack_height)
        val gap = resources.getDimension(R.dimen.modern_stack_gap)
        val radius = resources.getDimension(R.dimen.modern_stack_radius)
        val stackBottom = top - gap
        val stackTop = stackBottom - height

        // Rounded only at the top
        stackPath.reset()
        rect.set(left + inset, stackTop, right - inset, stackTop + radius * 2)
        stackPath.addRoundRect(rect, floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f), Path.Direction.CW)
        canvas.save()
        canvas.clipRect(left + inset, stackTop, right - inset, stackBottom)
        canvas.drawPath(stackPath, stackPaint)
        canvas.restore()
    }

    private fun animateRing(target: Float) {
        ringAnimator?.cancel()

        ringAnimator = ValueAnimator.ofFloat(ringAlpha, target).apply {
            duration = ModernTheme.ANIM_FAST_MS.toLong()
            interpolator = ModernTheme.fastInterpolator()
            addUpdateListener { animation ->
                ringAlpha = animation.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun updateResumeProgress() {
        val width = thumbFrame.layoutParams?.width ?: 0
        val params = resumeProgress.layoutParams
        params.width = (width * min(progress, 1f)).roundToInt()
        resumeProgress.layoutParams = params
    }

    /**
     * Rounded (or round) thumbnail from Android 5.0, square before.
     */
    private fun clipThumbnail() {
        thumbFrame.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (cardKind == KIND_CHANNEL) {
                    outline.setOval(0, 0, view.width, view.height)
                } else {
                    outline.setRoundRect(0, 0, view.width, view.height, thumbRadius)
                }
            }
        }
        thumbFrame.clipToOutline = true
    }

    private fun invalidateThumbOutline() {
        thumbFrame.invalidateOutline()
    }

    companion object {
        const val KIND_VIDEO = 0
        const val KIND_PLAYLIST = 1
        const val KIND_CHANNEL = 2
        const val KIND_TAB = 3
        private const val PREVIEW_START_DELAY_MS = 2_000L
        private const val PREVIEW_STOP_DELAY_MS = 500L

        @JvmStatic
        fun kindOf(video: Video): Int {
            // A channel too, which opens a tab of its page: no avatar of its own
            if (video.channelTab != MediaItem.CHANNEL_TAB_NONE) {
                return KIND_TAB
            }

            // Channels section with the old look: the channels are items of the uploads group.
            // Blocked channels section: also a channel blocked by its name alone, without the id (the same round tile as the others).
            if (video.isChannel() || !video.hasVideo() && (video.belongsToChannelUploads() || video.belongsToBlockedChannels())) {
                return KIND_CHANNEL
            }

            if (!video.hasVideo() && (video.hasPlaylist() || video.isPlaylistAsChannel() || video.isMix())) {
                return KIND_PLAYLIST
            }

            return KIND_VIDEO
        }

        private fun applyLineHeight(view: TextView, lineHeightPx: Int) {
            val fontMetrics = view.paint.fontMetricsInt
            val fontHeight = fontMetrics.descent - fontMetrics.ascent
            view.setLineSpacing((lineHeightPx - fontHeight).toFloat(), 1f)
        }

        private fun withMarks(@Nullable marks: CharSequence?, @Nullable line: CharSequence?): CharSequence? {
            if (TextUtils.isEmpty(marks)) {
                return line
            }

            return if (TextUtils.isEmpty(line)) marks else TextUtils.concat(marks, " " + Video.TERTIARY_TEXT_DELIM + " ", line)
        }

        private fun setTextOrHide(view: TextView, text: CharSequence?) {
            view.text = text
            view.visibility = if (TextUtils.isEmpty(text)) View.GONE else View.VISIBLE
        }

        private fun setSize(view: View, width: Int, height: Int) {
            val params = view.layoutParams
            params.width = width
            if (height > 0) {
                params.height = height
            }
            view.layoutParams = params
        }
    }
}
