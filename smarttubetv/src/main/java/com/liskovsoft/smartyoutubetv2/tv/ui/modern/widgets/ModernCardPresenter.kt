package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Pair
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Nullable
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Transformation
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Binds [Video] items to [ModernVideoCard].<br></br>
 * Clicks are handled by the host, long press by [LongClickPresenter].
 */
class ModernCardPresenter @JvmOverloads constructor(
    private val widthResId: Int = 0,
    private val thumbHeightResId: Int = 0
) : LongClickPresenter() {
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

    /**
     * As the classic cards (see VideoCardPresenter): a new card shows when its image is in, together with the others bound with it
     */
    fun enableImageHold(hold: CardHold) {
        this.hold = hold
    }

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context

        if (thumbQuality == -1) {
            thumbQuality = MainUIData.instance(context).thumbQuality
            previewType = MainUIData.instance(context).cardPreviewType
            multilineTitle = MainUIData.instance(context).isCardMultilineTitleEnabled
            titleAutoScroll = MainUIData.instance(context).isCardTextAutoScrollEnabled
            titleScrollSpeed = MainUIData.instance(context).cardTextScrollSpeed
            roundedCorners = MainUIData.instance(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
        }

        val card = LayoutInflater.from(context).inflate(R.layout.modern_video_card, parent, false) as ModernVideoCard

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
        super.onBindViewHolder(viewHolder, item)

        val card = viewHolder.view as ModernVideoCard
        val video = item as Video
        val context = card.context

        card.setPreviewType(previewType)
        card.setTitleOptions(multilineTitle, titleAutoScroll, titleScrollSpeed)
        card.setRoundedCorners(roundedCorners)
        card.bind(video)

        // A tab of a channel's page has its icon, no image (none comes with it): it shows at once, even bound again in place of a held card
        if (card.kind == ModernVideoCard.KIND_TAB) {
            hold?.drop(card)
            shownImages.remove(card)
            pendingImages.remove(card)
            shownSizes.remove(card)
            Glide.with(context.applicationContext).clear(card.thumbView)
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
    private fun refreshImage(card: ModernVideoCard, video: Video, imageUrl: String?) {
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
    private fun loadImage(card: ModernVideoCard, video: Video, imageUrl: String?, keepShown: Boolean) {
        shownImages.remove(card)
        shownSizes.remove(card)

        // A new or recycled card has no image (see onUnbindViewHolder). One bound again in place has it, so it isn't hidden.
        val isHeld = hold != null && card.thumbView.drawable == null

        if (isHeld) {
            hold!!.hold(card)
        }

        val shownImage = if (keepShown && !isHeld) ViewUtil.copyOfImage(card.thumbView) else null

        // The host sizes the card right after this bind (see ModernRowsView/ModernGridView.applyCardSize): loading now would crop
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

    private fun loadImageNow(card: ModernVideoCard, video: Video, imageUrl: String?, @Nullable shownImage: Drawable?, isHeld: Boolean) {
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
        val shape: Transformation<Bitmap> = CenterCrop()
        val size = bucketSize(card.thumbWidth, card.thumbHeight)
        val width = size[0]
        val height = size[1]

        // As the classic cards: each failed url falls back to the next one (a dead one is skipped from then on), the last to none
        val urls = VideoCardPresenter.getImageUrls().get(imageUrl, video.cardImageUrl, video.videoId)
        // Network loads fade in, memory cache hits show at once. A held card shows complete, with the others (see CardHold): a fade
        // would still be running when they show.
        val transition = if (isHeld) DrawableTransitionOptions().dontTransition()
        else DrawableTransitionOptions.withCrossFade(ModernTheme.ANIM_FAST_MS)
        var request: RequestBuilder<Drawable>? = null

        for (i in urls.indices.reversed()) {
            val url = urls[i]
            // Its version: one that changed at its url is downloaded again (see ImageRefresh)
            val version = ImageRefresh.getVersion(context, url)
            val fallback = request

            request = Glide.with(context)
                .load(url)
                .placeholder(shownImage)
                // Decode at a bucket size (see bucketSize): maxres sources are 1280px wide for ~500px cards
                .override(width, height)
                .transform(shape)
                .transition(transition)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .signature(ImageRefresh.getSignature(version))
                .listener(ImageListener(card, video, imageUrl, version, width, height, isHeld, fallback == null))

            if (card.kind == ModernVideoCard.KIND_PLAYLIST) {
                request = request.addListener(StackColorListener(card))
            }

            if (fallback != null) {
                request = request.error(fallback)
            }
        }

        request!!.into(card.thumbView)
    }

    /**
     * The size a thumbnail is decoded at: the card's size rounded up to a bucket (its shape kept), so a shelf
     * growing on focus (528px to 720px) reuses the shown image instead of writing a second cached copy
     * of it to flash. Wider than the largest bucket: the card's own size.
     */
    private fun bucketSize(width: Int, height: Int): IntArray {
        if (width <= 0 || height <= 0) {
            return intArrayOf(Target.SIZE_ORIGINAL, Target.SIZE_ORIGINAL)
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
    private fun onThumbSizeChanged(card: ModernVideoCard) {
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

    private fun needsReload(card: ModernVideoCard, width: Int, height: Int): Boolean {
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

    private fun isImageShown(card: ModernVideoCard, imageUrl: String?): Boolean {
        val shown = shownImages[card]

        return imageUrl != null && shown != null && card.thumbView.drawable != null &&
                (imageUrl == shown.first || imageUrl == shown.second)
    }

    /**
     * Notes the image the card shows, and shows the held card when it's in. Only the failure of the last url counts. The image shown
     * is checked (see ImageRefresh).
     */
    private inner class ImageListener(
        private val card: ModernVideoCard,
        private val video: Video,
        private val imageUrl: String?,
        private val version: Long,
        private val width: Int,
        private val height: Int,
        private val isHeld: Boolean,
        private val isLast: Boolean
    ) : RequestListener<Drawable> {
        override fun onLoadFailed(
            @Nullable e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean
        ): Boolean {
            if (model is String && VideoCardPresenter.isNotFound(e)) {
                VideoCardPresenter.getImageUrls().setMissing(model)
            }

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
            shownSizes[card] = intArrayOf(width, height)

            if (isHeld) {
                hold!!.ready(card)
            }

            ImageRefresh.onShown(card.context, model, version, dataSource) { refreshImage(card, video, imageUrl) }

            // The host resized the card while the image was loading (e.g. its shelf took the focus): load it again at that size
            if (needsReload(card, width, height)) {
                card.post {
                    val shown = shownImages[card]

                    if (shown != null && imageUrl == shown.first) {
                        loadImage(card, video, imageUrl, true)
                    }
                }
            }

            return false
        }
    }

    /**
     * Playlist stack takes the darkened average color of the thumbnail.
     */
    private class StackColorListener(private val card: ModernVideoCard) : RequestListener<Drawable> {
        override fun onLoadFailed(
            @Nullable e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean
        ): Boolean {
            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any?,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean
        ): Boolean {
            if (resource is BitmapDrawable) {
                val bitmap = resource.bitmap
                if (bitmap != null && !bitmap.isRecycled) {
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
            }
            return false
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        super.onUnbindViewHolder(viewHolder)

        val card = viewHolder.view as ModernVideoCard

        hold?.drop(card)
        shownImages.remove(card)
        pendingImages.remove(card)
        shownSizes.remove(card)
        Glide.with(card.context.applicationContext).clear(card.thumbView)
        card.thumbView.setImageDrawable(null)
    }

    private companion object {
        // The widths thumbnails are decoded at, rounded up to: one cached copy per image instead of one per card size
        private val SIZE_BUCKETS = intArrayOf(360, 720, 1080, 1440, 1920, 2560)
    }
}
