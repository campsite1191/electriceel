package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.widget.ImageView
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
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernVideoCard

/**
 * Thumbnail of a Compose modern card. Loads through Glide with the same fallbacks, size buckets, image
 * refresh and playlist stack coloring as ModernVideoCard's card presenter.
 */
class ModernThumbnailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ImageView(context, attrs) {
    private data class LoadKey(
        val imageUrl: String?,
        val fallbackUrl: String?,
        val videoId: String?,
        val width: Int,
        val height: Int,
        val version: Long,
    )

    private var loadKey: LoadKey? = null
    private var pendingKey: LoadKey? = null
    private var boundVideo: Video? = null
    private var onStackColor: ((Int) -> Unit)? = null
    private var onReady: (() -> Unit)? = null

    init {
        scaleType = ScaleType.CENTER_CROP
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun bind(
        video: Video,
        imageUrl: String?,
        widthPx: Int,
        heightPx: Int,
        kind: Int,
        onStackColor: ((Int) -> Unit)?,
        onReady: (() -> Unit)?,
    ) {
        boundVideo = video
        this.onStackColor = if (kind == ModernVideoCard.KIND_PLAYLIST) onStackColor else null
        this.onReady = onReady

        if (kind == ModernVideoCard.KIND_TAB) {
            clear()
            return
        }

        val bucket = bucketSize(widthPx, heightPx)
        val version = ImageRefresh.getVersion(context, imageUrl)
        val key = LoadKey(imageUrl, video.cardImageUrl, video.videoId, bucket[0], bucket[1], version)

        if (key == pendingKey || (key == loadKey && drawable != null)) {
            return
        }

        val keepShown = loadKey?.imageUrl == imageUrl || loadKey?.fallbackUrl == imageUrl
        loadNow(video, key, keepShown)
    }

    fun clear() {
        loadKey = null
        pendingKey = null
        boundVideo = null
        onReady = null
        Glide.with(context.applicationContext).clear(this)
        setImageDrawable(null)
    }

    private fun loadNow(video: Video, key: LoadKey, keepShown: Boolean) {
        val context = context
        val activity = Utils.findActivity(context)

        if (activity != null && activity.isDestroyed) {
            loadKey = null
            pendingKey = null
            return
        }

        val urls = VideoCardPresenter.getImageUrls().get(key.imageUrl, key.fallbackUrl, key.videoId)
        pendingKey = key
        loadKey = null
        val shown = if (keepShown) drawable else null
        val shape: Transformation<Bitmap> = CenterCrop()
        val transition = DrawableTransitionOptions.withCrossFade(ModernTheme.ANIM_FAST_MS)

        var request: RequestBuilder<Drawable>? = null

        for (i in urls.indices.reversed()) {
            val url = urls[i]
            val version = ImageRefresh.getVersion(context, url)
            val fallback = request

            request = Glide.with(context)
                .load(url)
                .placeholder(shown)
                .override(key.width, key.height)
                .transform(shape)
                .transition(transition)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .signature(ImageRefresh.getSignature(version))
                .listener(ImageListener(video, key, version, fallback == null))

            if (fallback != null) {
                request = request.error(fallback)
            }
        }

        request?.into(this)
    }

    private fun markShown(key: LoadKey, model: Any?, dataSource: DataSource, version: Long) {
        loadKey = key
        pendingKey = null
        onReady?.invoke()
        onReady = null

        ImageRefresh.onShown(context, model, version, dataSource) {
            post {
                val video = boundVideo ?: return@post
                val shown = loadKey ?: return@post
                if (shown.imageUrl == key.imageUrl) {
                    loadNow(video, shown.copy(version = ImageRefresh.getVersion(context, key.imageUrl)), keepShown = true)
                }
            }
        }
    }

    override fun onDetachedFromWindow() {
        Glide.with(context.applicationContext).clear(this)
        super.onDetachedFromWindow()
    }

    private inner class ImageListener(
        private val video: Video,
        private val key: LoadKey,
        private val version: Long,
        private val isLast: Boolean,
    ) : RequestListener<Drawable> {
        override fun onLoadFailed(
            e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean,
        ): Boolean {
            if (model is String && VideoCardPresenter.isNotFound(e)) {
                VideoCardPresenter.getImageUrls().setMissing(model)
            }
            if (isLast) {
                pendingKey = null
                if (loadKey == null) {
                    loadKey = key
                }
                onReady?.invoke()
                onReady = null
            }
            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean,
        ): Boolean {
            onStackColor?.let { callback ->
                if (resource is BitmapDrawable) {
                    val bitmap = resource.bitmap
                    if (!bitmap.isRecycled) {
                        val pixel = Bitmap.createScaledBitmap(bitmap, 1, 1, true)
                        val color = pixel.getPixel(0, 0)
                        val darken = 0.6f
                        callback(
                            Color.rgb(
                                (Color.red(color) * darken).toInt(),
                                (Color.green(color) * darken).toInt(),
                                (Color.blue(color) * darken).toInt(),
                            ),
                        )
                    }
                }
            }
            markShown(key, model, dataSource, version)
            return false
        }
    }

    companion object {
        private val SIZE_BUCKETS = intArrayOf(360, 720, 1080, 1440, 1920, 2560)

        internal fun bucketSize(width: Int, height: Int): IntArray {
            if (width <= 0 || height <= 0) {
                return intArrayOf(Target.SIZE_ORIGINAL, Target.SIZE_ORIGINAL)
            }
            for (bucket in SIZE_BUCKETS) {
                if (width <= bucket) {
                    return intArrayOf(bucket, maxOf(1, Math.round(bucket * height.toFloat() / width)))
                }
            }
            return intArrayOf(width, height)
        }
    }
}
