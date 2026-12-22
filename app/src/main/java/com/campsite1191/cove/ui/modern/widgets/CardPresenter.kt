package com.campsite1191.cove.ui.modern.widgets

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.util.Pair
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Nullable
import androidx.leanback.widget.Presenter
import coil3.dispose
import coil3.load
import coil3.request.crossfade
import coil3.request.error
import coil3.request.placeholder
import coil3.size.Scale
import coil3.toBitmap
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.util.ClickbaitRemover
import com.campsite1191.cove.util.ImageRefresh
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.CardHold
import com.campsite1191.cove.presenter.VideoCardPresenter
import com.campsite1191.cove.presenter.base.LongClickHelper
import com.campsite1191.cove.presenter.base.LongClickable
import com.campsite1191.cove.presenter.base.OnItemLongPressedListener
import com.campsite1191.cove.ui.modern.common.Theme
import com.campsite1191.cove.util.ViewUtil
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import com.campsite1191.cove.di.MainUIDataEntryPoint

/**
 * Binds [Video] items to [VideoCardView].<br></br>
 * Clicks are handled by the host, long press by [LongClickHelper].
 */
class CardPresenter @JvmOverloads constructor(
    private val widthResId: Int = 0,
    private val thumbHeightResId: Int = 0
) : Presenter(), LongClickable {
    private val longClicks = LongClickHelper()
    private var thumbQuality = -1
    private var previewType = 0
    private var multilineTitle = false
    private var titleScrollSpeed = 0f
    private var titleAutoScroll = false
    private var roundedCorners = false
    private var hold: CardHold? = null
    // The image a card shows: the url asked for, and the one it came from (the original, when that one failed)
    private val shownImages = WeakHashMap<View, Pair<String, String>>()
    // The load a card is still waiting on once its host has sized it (see onBindViewHolder): token identity, so a load superseded
    // by a second bind of the same url doesn't run too
    private val pendingImages = WeakHashMap<View, Any>()
    // The size the image a card shows was loaded at: the host may grow the card after the load (see OnThumbSizeChangedListener)
    private val shownSizes = WeakHashMap<View, IntArray>()

    override fun setOnItemViewLongPressedListener(listener: OnItemLongPressedListener?) {
        longClicks.setOnItemViewLongPressedListener(listener)
    }

    /**
     * As the classic cards (see VideoCardPresenter): a new card shows when its image is in, together with the others bound with it
     */
    fun enableImageHold(hold: CardHold) {
        this.hold = hold
    }

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context

        if (thumbQuality == -1) {
            thumbQuality = MainUIDataEntryPoint.from(context).thumbQuality
            previewType = MainUIDataEntryPoint.from(context).cardPreviewType
            multilineTitle = MainUIDataEntryPoint.from(context).isCardMultilineTitleEnabled
            titleAutoScroll = MainUIDataEntryPoint.from(context).isCardTextAutoScrollEnabled
            titleScrollSpeed = MainUIDataEntryPoint.from(context).cardTextScrollSpeed
            roundedCorners = MainUIDataEntryPoint.from(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
        }

        val card = LayoutInflater.from(context).inflate(R.layout.video_card, parent, false) as VideoCardView

        if (widthResId != 0) {
            card.setThumbSize(
                context.resources.getDimensionPixelSize(widthResId),
                context.resources.getDimensionPixelSize(thumbHeightResId)
            )
        }

        // A shelf that takes the focus grows its cards: the image is loaded again at the bigger size (see onThumbSizeChanged)
        card.setOnThumbSizeChangedListener { onThumbSizeChanged(card) }

        return ViewHolder(card)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        longClicks.bindLongClicks(viewHolder.view, item)

        val card = viewHolder.view as VideoCardView
        val video = item as Video
        val context = card.context

        card.setPreviewType(previewType)
        card.setTitleOptions(multilineTitle, titleAutoScroll, titleScrollSpeed)
        card.setRoundedCorners(roundedCorners)
        card.bind(video)

        // A tab of a channel's page has its icon, no image (none comes with it): it shows at once, even bound again in place of a held card
        if (card.kind == VideoCardView.KIND_TAB) {
            hold?.drop(card)
            shownImages.remove(card)
            pendingImages.remove(card)
            shownSizes.remove(card)
            card.thumbView.dispose()
            card.thumbView.setImageDrawable(null)
            return
        }

        val activity = Utils.findActivity(context)

        if (activity != null && activity.isDestroyed) {
            return
        }

        val imageUrl = ClickbaitRemover.updateThumbnail(video, thumbQuality)

        // Bound again in place (e.g. synced, DeArrow): the image it shows stays, rather than blinking while it's loaded again
        if (isImageShown(card, imageUrl)) {
            return
        }

        loadImage(card, video, imageUrl, false)
    }

    /**
     * Its image changed at its url (see ImageRefresh): the new one, in place of the one it shows, which stays till it's in
     */
    private fun refreshImage(card: VideoCardView, video: Video, imageUrl: String?) {
        val activity = Utils.findActivity(card.context)

        // Not a card recycled for another video, nor one of a closed screen
        if (!isImageShown(card, imageUrl) || (activity != null && activity.isDestroyed)) {
            return
        }

        loadImage(card, video, imageUrl, true)
    }

    /**
     * @param keepShown the image the card shows stays till the new one is in
     */
    private fun loadImage(card: VideoCardView, video: Video, imageUrl: String?, keepShown: Boolean) {
        shownImages.remove(card)
        shownSizes.remove(card)

        // A new or recycled card has no image (see onUnbindViewHolder). One bound again in place has it, so it isn't hidden.
        val isHeld = hold != null && card.thumbView.drawable == null

        if (isHeld) {
            hold!!.hold(card)
        }

        val shownImage = if (keepShown && !isHeld) ViewUtil.copyOfImage(card.thumbView) else null

        // The host sizes the card right after this bind (see RowsView/GridView.applyCardSize): loading now would crop
        // a recycled card's image to the size of the shelf it came from (e.g. a short's portrait tile) and decode it at the smaller
        // size of a shelf that takes the focus.
        val pending = Any()
        pendingImages[card] = pending
        val load = Runnable {
            if (pendingImages[card] !== pending || card.video !== video) {
                return@Runnable
            }

            pendingImages.remove(card)
            loadImageNow(card, video, imageUrl, shownImage, isHeld)
        }

        if (!card.post(load)) {
            load.run()
        }
    }

    private fun loadImageNow(card: VideoCardView, video: Video, imageUrl: String?, @Nullable shownImage: Drawable?, isHeld: Boolean) {
        val context = card.context
        val activity = Utils.findActivity(context)

        if (activity != null && activity.isDestroyed) {
            if (isHeld) {
                hold!!.drop(card)
            }
            return
        }

        // The card clips the thumbnail with its outline (API 21+): no costly bitmap rounding per image
        // Electric Eel's min SDK is 24: the outline is always there
        val size = bucketSize(card.thumbWidth, card.thumbHeight)
        val width = size[0]
        val height = size[1]

        // As the classic cards: each failed url falls back to the next one (a dead one is skipped from then on), the last to none
        val urls = VideoCardPresenter.getImageUrls().get(imageUrl, video.cardImageUrl, video.videoId)

        loadUrl(card, video, imageUrl, urls, 0, shownImage, isHeld, width, height)
    }

    /**
     * Tries the url at [index], and the next one when it fails.
     */
    private fun loadUrl(
        card: VideoCardView,
        video: Video,
        imageUrl: String?,
        urls: List<String?>,
        index: Int,
        @Nullable shownImage: Drawable?,
        isHeld: Boolean,
        width: Int,
        height: Int
    ) {
        val context = card.context
        val url = urls[index]
        // Its version: one that changed at its url is downloaded again (see ImageRefresh)
        val version = ImageRefresh.getVersion(context, url)
        val isLast = index == urls.lastIndex

        card.thumbView.load(url) {
            if (shownImage != null) {
                placeholder(shownImage)
            }
            // Decode at a bucket size (see bucketSize): maxres sources are 1280px wide for ~500px cards
            if (width > 0 && height > 0) {
                size(width, height)
            }
            scale(Scale.FILL)
            // Network loads fade in, memory cache hits show at once. A held card shows complete, with the others (see CardHold): a fade
            // would still be running when they show.
            if (!isHeld) {
                crossfade(Theme.ANIM_FAST_MS)
            }
            // The plain key for the first version, as before any image changed
            if (version != 0L) {
                memoryCacheKeyExtra(ImageRefresh.VERSION_KEY, ImageRefresh.getVersionKey(version))
                if (url != null) {
                    diskCacheKey(ImageRefresh.getDiskCacheKey(url, version))
                }
            }
            listener(
                onError = { request, result ->
                    val model = request.data
                    if (model is String && VideoCardPresenter.isNotFound(result.throwable)) {
                        VideoCardPresenter.getImageUrls().setMissing(model)
                    }

                    if (isLast && isHeld) {
                        hold!!.ready(card)
                    }

                    if (!isLast) {
                        loadUrl(card, video, imageUrl, urls, index + 1, shownImage, isHeld, width, height)
                    }
                },
                onSuccess = { request, result ->
                    val model = request.data
                    shownImages[card] = Pair(imageUrl, if (model is String) model else null)
                    shownSizes[card] = intArrayOf(width, height)

                    if (isHeld) {
                        hold!!.ready(card)
                    }

                    if (card.kind == VideoCardView.KIND_PLAYLIST) {
                        setStackColor(card, result.image)
                    }

                    ImageRefresh.onShown(card.context, model, version, result.dataSource) {
                        refreshImage(card, video, imageUrl)
                    }

                    // The host resized the card while the image was loading (e.g. its shelf took the focus): load it again at that size
                    if (needsReload(card, width, height)) {
                        card.post {
                            val shown = shownImages[card]

                            if (shown != null && imageUrl == shown.first) {
                                loadImage(card, video, imageUrl, true)
                            }
                        }
                    }
                }
            )
            if (!isLast && shownImage != null) {
                // An intermediate failure stays invisible: the next url is tried
                error(shownImage)
            }
        }
    }

    /**
     * Playlist stack takes the darkened average color of the thumbnail.
     */
    private fun setStackColor(card: VideoCardView, image: coil3.Image) {
        val bitmap = image.toBitmap()
        if (bitmap.isRecycled) {
            return
        }
        val pixel = Bitmap.createScaledBitmap(bitmap, 1, 1, true)
        val color = pixel.getPixel(0, 0)
        val darken = 0.6f
        card.setStackColor(
            Color.rgb(
                (Color.red(color) * darken).roundToInt(),
                (Color.green(color) * darken).roundToInt(),
                (Color.blue(color) * darken).roundToInt()
            )
        )
    }

    /**
     * The size a thumbnail is decoded at: the card's size rounded up to a bucket (its shape kept), so a shelf
     * growing on focus (528px to 720px) reuses the shown image instead of writing a second cached copy
     * of it to flash. Wider than the largest bucket: the card's own size.
     */
    private fun bucketSize(width: Int, height: Int): IntArray {
        if (width <= 0 || height <= 0) {
            // No size: the view's own (see loadUrl)
            return intArrayOf(0, 0)
        }

        for (bucket in SIZE_BUCKETS) {
            if (width <= bucket) {
                return intArrayOf(bucket, max(1, (bucket * height.toFloat() / width).roundToInt()))
            }
        }

        return intArrayOf(width, height)
    }

    /**
     * The host resized the card: a shelf that takes the focus grows its cards, a recycled card takes the shape of another kind
     * (e.g. a short's portrait tile for a video). The image is loaded again when the one shown is too small or of another shape.
     */
    private fun onThumbSizeChanged(card: VideoCardView) {
        val shown = shownImages[card]
        val size = shownSizes[card]

        if (shown == null || size == null || !needsReload(card, size[0], size[1])) {
            return
        }

        card.post {
            // Not a card recycled for another video meanwhile
            if (shown == shownImages[card]) {
                loadImage(card, card.video!!, shown.first, true)
            }
        }
    }

    private fun needsReload(card: VideoCardView, width: Int, height: Int): Boolean {
        val cardWidth = card.thumbWidth
        val cardHeight = card.thumbHeight

        if (cardWidth <= 0 || cardHeight <= 0 || width <= 0 || height <= 0) {
            return false
        }

        // Bigger than the image: it would blur. Another shape: it would crop it. The shapes are compared with a tolerance for the
        // rounding of a size to pixels.
        return cardWidth > width || cardHeight > height ||
                abs(cardWidth.toDouble() / cardHeight - width.toDouble() / height) > 0.01
    }

    private fun isImageShown(card: VideoCardView, imageUrl: String?): Boolean {
        val shown = shownImages[card]

        return imageUrl != null && shown != null && card.thumbView.drawable != null &&
                (imageUrl == shown.first || imageUrl == shown.second)
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        longClicks.unbindLongClicks(viewHolder.view)

        val card = viewHolder.view as VideoCardView

        hold?.drop(card)
        shownImages.remove(card)
        pendingImages.remove(card)
        shownSizes.remove(card)
        card.thumbView.dispose()
        card.thumbView.setImageDrawable(null)
    }

    private companion object {
        // The widths thumbnails are decoded at, rounded up to: one cached copy per image instead of one per card size
        private val SIZE_BUCKETS = intArrayOf(360, 720, 1080, 1440, 1920, 2560)
    }
}
