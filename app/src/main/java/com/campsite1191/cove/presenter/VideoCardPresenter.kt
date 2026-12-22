package com.campsite1191.cove.presenter

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log
import android.util.Pair
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Presenter
import coil3.dispose
import coil3.load
import coil3.network.HttpException
import coil3.request.CachePolicy
import coil3.request.error
import coil3.request.placeholder
import coil3.size.Scale
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.controllers.VideoLoaderController
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.di.CategoryFilterDataEntryPoint
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.util.CardImageUrls
import com.campsite1191.cove.util.ClickbaitRemover
import com.campsite1191.cove.util.CompactInfo
import com.campsite1191.cove.util.ImageRefresh
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.base.LongClickHelper
import com.campsite1191.cove.presenter.base.LongClickable
import com.campsite1191.cove.presenter.base.OnItemLongPressedListener
import com.campsite1191.cove.browse.ui.video.GridFragmentHelper
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.widgets.complexcardview.ComplexImageCardView
import com.campsite1191.cove.util.ViewUtil
import java.util.Locale
import java.util.WeakHashMap
import com.campsite1191.cove.di.MainUIDataEntryPoint

/*
 * A CardPresenter is used to generate Views and bind Objects to them on demand.
 * It contains an Image CardView
 */
open class VideoCardPresenter : Presenter(), LongClickable {
    private val longClicks = LongClickHelper()
    private var defaultBackgroundColor = -1
    private var defaultTextColor = -1
    private var selectedBackgroundColor = -1
    private var selectedTextColor = -1
    private var cardPreviewType = 0
    private var thumbQuality = 0
    private var width = 0
    private var height = 0
    private var hold: CardHold? = null
    // The image a card shows: the url asked for, and the one it came from (the original, when that one failed)
    private val shownImages = WeakHashMap<View, Pair<String, String>>()
    // The video each card shows: the focus resting on a card fetches its formats ahead (see onFocusPrefetch)
    private val boundVideos = WeakHashMap<View, Video>()

    override fun setOnItemViewLongPressedListener(listener: OnItemLongPressedListener?) {
        longClicks.setOnItemViewLongPressedListener(listener)
    }

    /**
     * A new card shows when its image is in, together with the others bound with it (see CardHold)
     */
    fun enableImageHold() {
        enableImageHold(CardHold())
    }

    /**
     * Shares the hold with the other presenters of the view (e.g. of the shorts, of the rows), so all their cards bound together show together
     */
    fun enableImageHold(hold: CardHold) {
        this.hold = hold
    }

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context

        defaultBackgroundColor = ColorScheme.cardBackground(context, false)
        defaultTextColor = ContextCompat.getColor(context, R.color.card_default_text)
        selectedBackgroundColor = ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardSelectedBackground))
        selectedTextColor = ContextCompat.getColor(context, R.color.card_selected_text_grey)

        cardPreviewType = getCardPreviewType(context)
        thumbQuality = getThumbQuality(context)

        val isCardMultilineTitleEnabled = isCardMultilineTitleEnabled(context)
        val isCardMultilineSubtitleEnabled = isCardMultilineSubtitleEnabled(context)
        val isCardTextAutoScrollEnabled = isCardTextAutoScrollEnabled(context)
        val cardTextScrollSpeed = getCardTextScrollSpeed(context)

        updateDimensions(context)

        val cardView = object : ComplexImageCardView(context) {
            private val prefetch = Runnable { prefetchFocused(this) }

            override fun setSelected(selected: Boolean) {
                updateCardBackgroundColor(this, selected)
                updateMarkShade(this, selected)
                super.setSelected(selected)
                onFocusPrefetch(this, prefetch, selected)
            }

            override fun performClick(): Boolean {
                Utils.removeCallbacks(prefetch)
                return super.performClick()
            }

            override fun onDetachedFromWindow() {
                Utils.removeCallbacks(prefetch)
                super.onDetachedFromWindow()
            }
        }

        cardView.setTitleLinesNum(if (isCardMultilineTitleEnabled) 2 else 1)
        cardView.setContentLinesNum(if (isCardMultilineSubtitleEnabled) 2 else 1)
        cardView.enableTextAutoScroll(isCardTextAutoScrollEnabled)
        cardView.setTextScrollSpeed(cardTextScrollSpeed)
        cardView.isFocusable = true
        cardView.isFocusableInTouchMode = true
        cardView.enableBadge(isBadgeEnabled())
        cardView.enableTitle(isTitleEnabled())
        cardView.enableContent(isContentEnabled())
        cardView.setBackgroundColor(defaultBackgroundColor) // background is temporarily visible during animations
        updateCardBackgroundColor(cardView, false)
        return ViewHolder(cardView)
    }

    /**
     * The focus rests on the card (it's selected) for VideoLoaderController#FOCUS_PREFETCH_DWELL_MS: the formats of its video are fetched
     * ahead, so it opens without waiting for them, as the modern skin's cards do (see VideoCardView). Not with the card previews on: a
     * preview loads the video itself.
     */
    private fun onFocusPrefetch(cardView: View, prefetch: Runnable, selected: Boolean) {
        val video = boundVideos[cardView]

        if (!selected) {
            Utils.removeCallbacks(prefetch)
            VideoLoaderController.onFocusLeft(video)
        } else if (video != null && video.videoId != null && cardPreviewType == MainUIData.CARD_PREVIEW_DISABLED) {
            Utils.postDelayed(prefetch, VideoLoaderController.FOCUS_PREFETCH_DWELL_MS)
        }
    }

    private fun prefetchFocused(cardView: View) {
        val video = boundVideos[cardView]

        if (video != null && cardView.isSelected) {
            VideoLoaderController.prefetchFocused(video)
        }
    }

    private fun updateCardBackgroundColor(view: ComplexImageCardView, selected: Boolean) {
        val backgroundColor = if (selected) selectedBackgroundColor else defaultBackgroundColor
        val textColor = if (selected) selectedTextColor else defaultTextColor

        // Both background colors should be set because the view's
        // background is temporarily visible during animations.
        // NOTE: has visual bug with rounded corners
        //view.setBackgroundColor(backgroundColor);

        view.findViewById<View>(R.id.info_field)?.setBackgroundColor(backgroundColor)

        view.findViewById<TextView>(R.id.title_text)?.setTextColor(textColor)
        view.findViewById<TextView>(R.id.content_text)?.setTextColor(textColor)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        longClicks.bindLongClicks(viewHolder.view, item)

        val video = item as Video

        val cardView = viewHolder.view as ComplexImageCardView
        val context = cardView.context
        boundVideos[cardView] = video

        cardView.setTitleText(video.getTitle())
        cardView.setContentText(getContentText(context, video, cardView.isSelected))
        // Count progress that very close to zero. E.g. when user closed video immediately.
        cardView.setProgress(if (video.percentWatched > 0 && video.percentWatched < 1) 1 else Math.round(video.percentWatched))
        cardView.setBadgeText(getBadgeText(context, video))
        cardView.setBadgeColor(
            if (isBadgeHighlighted(video)) ContextCompat.getColor(context, com.campsite1191.cove.R.color.dark_red)
            else ContextCompat.getColor(context, com.campsite1191.cove.R.color.black)
        )

        if (cardPreviewType != MainUIData.CARD_PREVIEW_DISABLED) {
            cardView.setPreview(video)
            cardView.setMute(cardPreviewType == MainUIData.CARD_PREVIEW_MUTED)
        }

        cardView.setMainImageDimensions(width, height)

        if (context is Activity && context.isDestroyed) {
            // Coil's ImageView target: no load for a destroyed activity
            return
        }

        val imageUrl = getCardImageUrl(video, thumbQuality)

        // Bound again in place (e.g. synced): the image it shows stays, rather than blinking while it's loaded again
        if (isImageShown(cardView, imageUrl)) {
            return
        }

        loadImage(cardView, video, imageUrl)
    }

    /**
     * Its image changed at its url (see ImageRefresh): the new one, in place of the one it shows, which stays till it's in
     */
    private fun refreshImage(cardView: ComplexImageCardView, video: Video, imageUrl: String?) {
        // Through the wrappers of the context (e.g. a theme's), as Coil finds it
        val activity = Utils.findActivity(cardView.context)

        // Not a card recycled for another video, nor one of a closed screen (later than its bind: Coil can't load for it)
        if (!isImageShown(cardView, imageUrl) || (activity != null && activity.isDestroyed)) {
            return
        }

        loadImage(cardView, video, imageUrl)
    }

    private fun loadImage(cardView: ComplexImageCardView, video: Video, imageUrl: String?) {
        val context = cardView.context
        shownImages.remove(cardView)

        // A new or recycled card has no image (see onUnbindViewHolder). One bound again in place (e.g. synced) has it, so it isn't hidden.
        val isHeld = hold != null && cardView.getMainImageView().drawable == null

        if (isHeld) {
            hold!!.hold(cardView)
        }

        // A new image of a card bound again in place (e.g. DeArrow's): the one it shows stays till the new one is in
        val shownImage = if (isHeld) null else ViewUtil.copyOfImage(cardView.getMainImageView())

        // Each failed url falls back to the next one, the last to the placeholder
        val urls = imageUrls.get(imageUrl, video.cardImageUrl, video.videoId)

        loadUrl(cardView, video, imageUrl, urls, 0, shownImage, isHeld)
    }

    /**
     * Tries the url at [index], and the next one when it fails: the last shows the placeholder.
     */
    private fun loadUrl(
        cardView: ComplexImageCardView,
        video: Video,
        imageUrl: String?,
        urls: List<String?>,
        index: Int,
        @Nullable shownImage: Drawable?,
        isHeld: Boolean
    ) {
        val context = cardView.context
        val url = urls[index]
        // Its version: one that changed at its url is downloaded again (see ImageRefresh)
        val version = ImageRefresh.getVersion(context, url)
        val isLast = index == urls.lastIndex

        cardView.getMainImageView().load(url) {
            if (shownImage != null) {
                placeholder(shownImage)
            }
            scale(Scale.FILL)
            // A still image, unlike the animated ones the old options were for: kept in memory, so a card bound again
            // (e.g. back in a section) shows it at once rather than reading it from disk or downloading it again
            memoryCachePolicy(CachePolicy.ENABLED)
            // improve image compression on low end devices
            if (width > 0 && height > 0) {
                size(width, height)
            }
            // Cache makes app crashing on old android versions
            diskCachePolicy(if (Build.VERSION.SDK_INT > 21) getDiskCachePolicy(url) else CachePolicy.DISABLED)
            // The plain key for the first version, as before any image changed
            if (version != 0L) {
                memoryCacheKeyExtra(ImageRefresh.VERSION_KEY, ImageRefresh.getVersionKey(version))
                if (url != null) {
                    diskCacheKey(ImageRefresh.getDiskCacheKey(url, version))
                }
            }
            listener(
                onError = { request, result ->
                    Log.e(TAG, "Coil load failed: ${result.throwable}")

                    val model = request.data
                    if (model is String && isNotFound(result.throwable)) {
                        imageUrls.setMissing(model)
                    }

                    if (isLast) {
                        if (isHeld) {
                            hold!!.ready(cardView)
                        }
                    } else {
                        loadUrl(cardView, video, imageUrl, urls, index + 1, shownImage, isHeld)
                    }
                },
                onSuccess = { request, result ->
                    val model = request.data
                    shownImages[cardView] = Pair(imageUrl, if (model is String) model else null)

                    if (isHeld) {
                        hold!!.ready(cardView)
                    }

                    ImageRefresh.onShown(cardView.context, model, version, result.dataSource) {
                        refreshImage(cardView, video, imageUrl)
                    }
                }
            )
            if (isLast) {
                error(com.campsite1191.cove.R.drawable.card_placeholder) // androidx.leanback.R.color.lb_grey
            } else if (shownImage != null) {
                // An intermediate failure stays invisible: the next url is tried
                error(shownImage)
            }
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        longClicks.unbindLongClicks(viewHolder.view)

        val cardView = viewHolder.view as ComplexImageCardView

        hold?.drop(cardView)
        shownImages.remove(cardView)
        boundVideos.remove(cardView)

        // Remove references to images so that the garbage collector can free up memory.
        cardView.setBadgeImage(null)
        cardView.setMainImage(null)

        // Cleanup Coil resources. https://chatgpt.com/share/682120c5-e428-8010-b848-371b2dec0cd5
        cardView.getMainImageView().dispose()
    }

    /**
     * The second title, shortened for a short (see CompactInfo), after the "AI", "Collab", "Watch later", "Show", "Members only" (YouTube's
     * label), "Top channel", "Topic",
     * category ("Music", "Gaming", "Sports", "News", "Tech") and "Streamed" or "Live" markers the video has.
     * The "Streamed" marker takes the word off the date ("Streamed • 5 hours ago").
     */
    private fun getContentText(context: Context, video: Video, selected: Boolean): CharSequence? {
        return addMarks(context, video, getSecondTitle(video), selected)
    }

    private fun updateDimensions(context: Context) {
        val dimens = getCardDimensPx(context)

        width = dimens.first
        height = dimens.second
    }

    protected open fun getCardImageUrl(video: Video, thumbQuality: Int): String? {
        return ClickbaitRemover.updateThumbnail(video, thumbQuality)
    }

    /**
     * The downloaded image is kept along with the card's size of it. Coil's disk cache only ever keeps the source image, so there is
     * one policy for all urls.
     */
    protected open fun getDiskCachePolicy(url: String?): CachePolicy {
        return CachePolicy.ENABLED
    }

    protected open fun getCardDimensPx(context: Context): Pair<Int, Int> {
        return GridFragmentHelper.getCardDimensPx(context, R.dimen.card_width, R.dimen.card_height, MainUIDataEntryPoint.from(context).videoGridScale)
    }

    protected fun isCardTextAutoScrollEnabled(context: Context): Boolean {
        return MainUIDataEntryPoint.from(context).isCardTextAutoScrollEnabled
    }

    protected fun getCardPreviewType(context: Context): Int {
        return MainUIDataEntryPoint.from(context).cardPreviewType
    }

    protected fun isCardMultilineTitleEnabled(context: Context): Boolean {
        return MainUIDataEntryPoint.from(context).isCardMultilineTitleEnabled
    }

    protected fun isCardMultilineSubtitleEnabled(context: Context): Boolean {
        return MainUIDataEntryPoint.from(context).isCardMultilineSubtitleEnabled
    }

    protected fun getCardTextScrollSpeed(context: Context): Float {
        return MainUIDataEntryPoint.from(context).cardTextScrollSpeed
    }

    protected fun getThumbQuality(context: Context): Int {
        return MainUIDataEntryPoint.from(context).thumbQuality
    }

    protected fun isContentEnabled(): Boolean {
        return true
    }

    protected fun isTitleEnabled(): Boolean {
        return true
    }

    protected fun isBadgeEnabled(): Boolean {
        return true
    }

    private fun isImageShown(cardView: ComplexImageCardView, imageUrl: String?): Boolean {
        val shown = shownImages[cardView]

        return imageUrl != null && shown != null && cardView.getMainImageView().drawable != null &&
                (imageUrl == shown.first || imageUrl == shown.second)
    }

    companion object {
        private val TAG = VideoCardPresenter::class.java.simpleName
        // The urls the card images are tried from, and the ones that aren't there, of all the cards
        private val imageUrls = CardImageUrls()

        /**
         * The second title without the markers: shortened for a short, without the "Streamed" word its marker says instead
         */
        @JvmStatic
        fun getSecondTitle(video: Video): CharSequence? {
            val secondTitle = if (video.isStreamedMarked) CompactInfo.removeStreamed(video.getSecondTitle()) else video.getSecondTitle()
            return if (video.isShorts) CompactInfo.compact(secondTitle) else secondTitle
        }

        /**
         * Only the markers of the video ("AI • Collab • Streamed"), null when it has none (e.g. for the cards of another skin)
         *
         * @param selected the card has a light background: the markers take their darker shade
         */
        @JvmStatic
        @Nullable
        fun getMarks(context: Context, video: Video, selected: Boolean): CharSequence? {
            val marks = addMarks(context, video, null, selected)
            return if (TextUtils.isEmpty(marks)) null else marks
        }

        /**
         * The text after the markers of the video, in the order of the settings
         */
        @JvmStatic
        fun addMarks(context: Context, video: Video, text: CharSequence?, selected: Boolean): CharSequence? {
            var text = text

            if (video.isStreamedMarked) {
                text = addMark(context, text, com.campsite1191.cove.R.string.streamed_label, StreamedDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.isLiveMarked) {
                text = addMark(context, text, com.campsite1191.cove.R.string.live_label, StreamedDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.categoryMarks != 0) {
                text = addCategoryMarks(context, text, video.categoryMarks, selected)
            }

            if (video.isExploreTopicMarked) {
                text = addMark(context, text, com.campsite1191.cove.R.string.explore_topic_label, ExploreTopicsDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.isTopChannelMarked) {
                text = addMark(context, text, com.campsite1191.cove.R.string.top_channel_label, TopChannelsDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.isMembersMarked) {
                text = addMark(context, text, getMembersLabel(context, video), MembersDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.isShowMarked) {
                text = addMark(context, text, com.campsite1191.cove.R.string.show_label, ShowsDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.isInWatchLater) {
                text = addMark(context, text, com.campsite1191.cove.R.string.watch_later_label, WatchLaterDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.isCollaboration) {
                text = addMark(context, text, com.campsite1191.cove.R.string.collaboration_mark, CollaborationsDataEntryPoint.from(context).getMarkColor(), selected)
            }

            if (video.aiMarkList != -1) {
                text = addMark(context, text, com.campsite1191.cove.R.string.aislist_mark, AiSListFilterDataEntryPoint.from(context).getMarkColor(video.aiMarkList), selected)
            }

            return text
        }

        /**
         * As YouTube labels it, "Members only" or "Members first", in the language asked for. The app's "Members only" for a badge without a
         * label.
         */
        private fun getMembersLabel(context: Context, video: Video): CharSequence {
            return if (!TextUtils.isEmpty(video.membersLabel)) video.membersLabel!! else context.getString(com.campsite1191.cove.R.string.members_only_label)
        }

        /**
         * The badge on the image: new content, live, a short (not in the Shorts section, where every card is one), else the
         * video's own (its duration)
         */
        @JvmStatic
        fun getBadgeText(context: Context, video: Video): String? {
            return if (video.hasNewContent) context.getString(com.campsite1191.cove.R.string.badge_new_content)
            else if (video.isLive) context.getString(com.campsite1191.cove.R.string.badge_live)
            else if (video.isShorts && !video.belongsToShorts()) context.getString(com.campsite1191.cove.R.string.header_shorts).uppercase(Locale.getDefault())
            else video.badge
        }

        /**
         * The badge stands out (dark red in the classic look) for new content, a live or an upcoming video
         */
        @JvmStatic
        fun isBadgeHighlighted(video: Video): Boolean {
            return video.hasNewContent || video.isLive || video.isUpcoming
        }

        /**
         * The urls the card images are tried from, and the ones that aren't there, of all the cards (of every skin)
         */
        @JvmStatic
        fun getImageUrls(): CardImageUrls {
            return imageUrls
        }

        /**
         * In the order of the settings: each marker goes before the text, so the last category comes first
         *
         * @param categoryMarks bits by the index of the filter (see CategoryFilterData)
         */
        private fun addCategoryMarks(context: Context, text: CharSequence?, categoryMarks: Int, selected: Boolean): CharSequence? {
            val filters = CategoryFilterDataEntryPoint.from(context)
            var text = text

            for (i in filters.indices.reversed()) {
                if ((categoryMarks and (1 shl i)) != 0) {
                    text = addMark(context, text, filters[i].getLabelResId(), filters[i].getMarkColor(), selected)
                }
            }

            return text
        }

        /**
         * @param markColor the saved ARGB color of the marker or [AiSListFilterData.MARK_COLOR_OFF] (the card text color)
         */
        @JvmStatic
        fun addMark(context: Context, secondTitle: CharSequence?, markResId: Int, markColor: Int, selected: Boolean): CharSequence? {
            return addMark(context, secondTitle, context.getString(markResId), markColor, selected)
        }

        /**
         * @param label e.g. YouTube's own, in the language asked for (see getMembersLabel)
         */
        @JvmStatic
        fun addMark(context: Context, secondTitle: CharSequence?, label: CharSequence?, markColor: Int, selected: Boolean): CharSequence? {
            val mark = SpannableString(label)
            mark.setSpan(StyleSpan(Typeface.BOLD), 0, mark.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            if (markColor != AiSListFilterData.MARK_COLOR_OFF) {
                mark.setSpan(MarkSpan(markColor, selected), 0, mark.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            return if (!TextUtils.isEmpty(secondTitle)) TextUtils.concat(mark, " " + Video.TERTIARY_TEXT_DELIM + " ", secondTitle) else mark
        }

        /**
         * The selected card has a light background, so the markers switch to their darker shade
         */
        private fun updateMarkShade(view: ComplexImageCardView, selected: Boolean) {
            val result = getMarkShaded(view.getContentText(), selected)

            if (result != null) {
                view.setContentText(result)
            }
        }

        /**
         * @return the text with the markers in the shade of the card state or null when they already are (or there's none)
         */
        internal fun getMarkShaded(text: CharSequence?, selected: Boolean): CharSequence? {
            if (text !is Spanned) {
                return null
            }

            val spanned = text
            val spans = spanned.getSpans(0, spanned.length, MarkSpan::class.java)

            if (spans.isEmpty() || spans[0].selected == selected) {
                return null
            }

            val result = SpannableString(text)

            for (span in spans) {
                val start = result.getSpanStart(span)
                val end = result.getSpanEnd(span)
                result.removeSpan(span)
                result.setSpan(MarkSpan(span.color, selected), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            return result
        }

        /**
         * The url isn't there (404): the next one is tried right away from now on (see CardImageUrls)
         */
        @JvmStatic
        fun isNotFound(@Nullable e: Throwable?): Boolean {
            var cause: Throwable? = e
            val seen = HashSet<Throwable>()

            while (cause != null && seen.add(cause)) {
                if (cause is HttpException && cause.response.code == 404) {
                    return true
                }
                cause = cause.cause
            }

            return false
        }
    }

    /**
     * Colors a marker ("AI", "Collab", "Watch later", "Show", "Top channel", "Streamed", "Live") with the shade of the saved color that suits the card background
     */
    private class MarkSpan(val color: Int, val selected: Boolean) :
        ForegroundColorSpan(AiSListFilterData.getMarkShade(color, selected))
}
