package com.campsite1191.cove.presenter

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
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
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.HttpException
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AiSListFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CategoryFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.CollaborationsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.ExploreTopicsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MembersData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.ShowsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.StreamedData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.TopChannelsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.WatchLaterData
import com.campsite1191.cove.smartyoutubetv2.common.utils.CardImageUrls
import com.campsite1191.cove.smartyoutubetv2.common.utils.ClickbaitRemover
import com.campsite1191.cove.smartyoutubetv2.common.utils.CompactInfo
import com.campsite1191.cove.smartyoutubetv2.common.utils.ImageRefresh
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.base.LongClickPresenter
import com.campsite1191.cove.ui.browse.video.GridFragmentHelper
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import com.campsite1191.cove.ui.widgets.complexcardview.ComplexImageCardView
import com.campsite1191.cove.util.ViewUtil
import java.util.Locale
import java.util.WeakHashMap

/*
 * A CardPresenter is used to generate Views and bind Objects to them on demand.
 * It contains an Image CardView
 */
open class VideoCardPresenter : LongClickPresenter() {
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

        defaultBackgroundColor = ModernColorScheme.cardBackground(context, false)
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
     * ahead, so it opens without waiting for them, as the modern skin's cards do (see ModernVideoCard). Not with the card previews on: a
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
        super.onBindViewHolder(viewHolder, item)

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
            if (isBadgeHighlighted(video)) ContextCompat.getColor(context, com.campsite1191.cove.smartyoutubetv2.common.R.color.dark_red)
            else ContextCompat.getColor(context, com.campsite1191.cove.smartyoutubetv2.common.R.color.black)
        )

        if (cardPreviewType != MainUIData.CARD_PREVIEW_DISABLED) {
            cardView.setPreview(video)
            cardView.setMute(cardPreviewType == MainUIData.CARD_PREVIEW_MUTED)
        }

        cardView.setMainImageDimensions(width, height)

        if (context is Activity && context.isDestroyed) {
            // Glide.with(context): IllegalArgumentException: You cannot start a load for a destroyed activity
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
        // Through the wrappers of the context (e.g. a theme's), as Glide finds it
        val activity = Utils.findActivity(cardView.context)

        // Not a card recycled for another video, nor one of a closed screen (later than its bind: Glide can't load for it)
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
        var request: RequestBuilder<Drawable>? = null

        for (i in urls.indices.reversed()) {
            val url = urls[i]
            // Its version: one that changed at its url is downloaded again (see ImageRefresh)
            val version = ImageRefresh.getVersion(context, url)
            val fallback = request

            request = Glide.with(context)
                //.asBitmap() // disable animation (webp, gif)
                .load(url)
                .placeholder(shownImage)
                .apply(ViewUtil.glideOptions())
                // A still image, unlike the animated ones the options are for: kept in memory, so a card bound again
                // (e.g. back in a section) shows it at once rather than reading it from disk or downloading it again
                .skipMemoryCache(false)
                // improve image compression on low end devices
                .override(width, height)
                // com.campsite1191.cove.util.CacheGlideModule
                // Cache makes app crashing on old android versions
                .diskCacheStrategy(if (Build.VERSION.SDK_INT > 21) getDiskCacheStrategy(url) else DiskCacheStrategy.NONE)
                .signature(ImageRefresh.getSignature(version))
                .listener(errorListener)
                .addListener(ImageListener(cardView, video, imageUrl, version, isHeld, fallback == null))

            request = if (fallback != null) request!!.error(fallback)
            else request!!.error(com.campsite1191.cove.smartyoutubetv2.common.R.drawable.card_placeholder) // androidx.leanback.R.color.lb_grey
        }

        request!!.into(cardView.getMainImageView())
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        super.onUnbindViewHolder(viewHolder)

        val cardView = viewHolder.view as ComplexImageCardView

        hold?.drop(cardView)
        shownImages.remove(cardView)
        boundVideos.remove(cardView)

        // Remove references to images so that the garbage collector can free up memory.
        cardView.setBadgeImage(null)
        cardView.setMainImage(null)

        // Cleanup Glide resources. https://chatgpt.com/share/682120c5-e428-8010-b848-371b2dec0cd5
        Glide.with(cardView.context.applicationContext).clear(cardView.getMainImageView())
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
     * The downloaded image is kept along with the card's size of it
     */
    protected open fun getDiskCacheStrategy(url: String?): DiskCacheStrategy {
        return DiskCacheStrategy.ALL
    }

    protected open fun getCardDimensPx(context: Context): Pair<Int, Int> {
        return GridFragmentHelper.getCardDimensPx(context, R.dimen.card_width, R.dimen.card_height, MainUIData.instance(context).videoGridScale)
    }

    protected fun isCardTextAutoScrollEnabled(context: Context): Boolean {
        return MainUIData.instance(context).isCardTextAutoScrollEnabled
    }

    protected fun getCardPreviewType(context: Context): Int {
        return MainUIData.instance(context).cardPreviewType
    }

    protected fun isCardMultilineTitleEnabled(context: Context): Boolean {
        return MainUIData.instance(context).isCardMultilineTitleEnabled
    }

    protected fun isCardMultilineSubtitleEnabled(context: Context): Boolean {
        return MainUIData.instance(context).isCardMultilineSubtitleEnabled
    }

    protected fun getCardTextScrollSpeed(context: Context): Float {
        return MainUIData.instance(context).cardTextScrollSpeed
    }

    protected fun getThumbQuality(context: Context): Int {
        return MainUIData.instance(context).thumbQuality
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

    private val errorListener = object : RequestListener<Drawable> {
        override fun onLoadFailed(
            @Nullable e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean
        ): Boolean {
            Log.e(TAG, "Glide load failed: $e")

            if (model is String && isNotFound(e)) {
                imageUrls.setMissing(model)
            }

            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any?,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean
        ): Boolean {
            return false
        }
    }

    private fun isImageShown(cardView: ComplexImageCardView, imageUrl: String?): Boolean {
        val shown = shownImages[cardView]

        return imageUrl != null && shown != null && cardView.getMainImageView().drawable != null &&
                (imageUrl == shown.first || imageUrl == shown.second)
    }

    /**
     * Notes the image the card shows, and shows the held card when it's in. Each url falls back to the next one
     * (see onBindViewHolder), so only the failure of the last counts. The image shown is checked (see ImageRefresh).
     */
    private inner class ImageListener(
        private val card: ComplexImageCardView,
        private val video: Video,
        private val imageUrl: String?,
        private val version: Long,
        private val isHeld: Boolean,
        private val isLast: Boolean
    ) : RequestListener<Drawable> {
        override fun onLoadFailed(
            @Nullable e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean
        ): Boolean {
            if (isLast && isHeld) {
                hold!!.ready(card)
            }

            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any?,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean
        ): Boolean {
            shownImages[card] = Pair(imageUrl, if (model is String) model else null)

            if (isHeld) {
                hold!!.ready(card)
            }

            ImageRefresh.onShown(card.context, model, version, dataSource) { refreshImage(card, video, imageUrl) }

            return false
        }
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
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.streamed_label, StreamedData.instance(context).getMarkColor(), selected)
            }

            if (video.isLiveMarked) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.live_label, StreamedData.instance(context).getMarkColor(), selected)
            }

            if (video.categoryMarks != 0) {
                text = addCategoryMarks(context, text, video.categoryMarks, selected)
            }

            if (video.isExploreTopicMarked) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.explore_topic_label, ExploreTopicsData.instance(context).getMarkColor(), selected)
            }

            if (video.isTopChannelMarked) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.top_channel_label, TopChannelsData.instance(context).getMarkColor(), selected)
            }

            if (video.isMembersMarked) {
                text = addMark(context, text, getMembersLabel(context, video), MembersData.instance(context).getMarkColor(), selected)
            }

            if (video.isShowMarked) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.show_label, ShowsData.instance(context).getMarkColor(), selected)
            }

            if (video.isInWatchLater) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.watch_later_label, WatchLaterData.instance(context).getMarkColor(), selected)
            }

            if (video.isCollaboration) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.collaboration_mark, CollaborationsData.instance(context).getMarkColor(), selected)
            }

            if (video.aiMarkList != -1) {
                text = addMark(context, text, com.campsite1191.cove.smartyoutubetv2.common.R.string.aislist_mark, AiSListFilterData.instance(context).getMarkColor(video.aiMarkList), selected)
            }

            return text
        }

        /**
         * As YouTube labels it, "Members only" or "Members first", in the language asked for. The app's "Members only" for a badge without a
         * label.
         */
        private fun getMembersLabel(context: Context, video: Video): CharSequence {
            return if (!TextUtils.isEmpty(video.membersLabel)) video.membersLabel!! else context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.members_only_label)
        }

        /**
         * The badge on the image: new content, live, a short (not in the Shorts section, where every card is one), else the
         * video's own (its duration)
         */
        @JvmStatic
        fun getBadgeText(context: Context, video: Video): String? {
            return if (video.hasNewContent) context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.badge_new_content)
            else if (video.isLive) context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.badge_live)
            else if (video.isShorts && !video.belongsToShorts()) context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.header_shorts).uppercase(Locale.getDefault())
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
         * @param categoryMarks bits by the index of the filter (see CategoryFilterData.all)
         */
        private fun addCategoryMarks(context: Context, text: CharSequence?, categoryMarks: Int, selected: Boolean): CharSequence? {
            val filters = CategoryFilterData.all(context)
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
        fun isNotFound(@Nullable e: GlideException?): Boolean {
            if (e == null) {
                return false
            }

            for (cause in e.rootCauses) {
                if (cause is HttpException && cause.statusCode == 404) {
                    return true
                }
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
