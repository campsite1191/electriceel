package com.campsite1191.cove.ui.modern.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.widget.ImageView
import coil3.dispose
import coil3.load
import coil3.request.crossfade
import coil3.request.placeholder
import coil3.size.Scale
import coil3.toBitmap
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.ImageRefresh
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.presenter.VideoCardPresenter
import com.campsite1191.cove.ui.modern.common.ModernTheme
import com.campsite1191.cove.ui.modern.widgets.ModernVideoCard

/**
 * Thumbnail of a Compose modern card. Loads through Coil with the same fallbacks, size buckets, image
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
        dispose()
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

        loadUrl(video, key, urls, 0, shown)
    }

    /**
     * Tries the url at [index], and the next one when it fails.
     */
    private fun loadUrl(video: Video, key: LoadKey, urls: List<String?>, index: Int, shown: Drawable?) {
        val url = urls[index]
        val version = ImageRefresh.getVersion(context, url)
        val isLast = index == urls.lastIndex

        load(url) {
            if (shown != null) {
                placeholder(shown)
            }
            if (key.width > 0 && key.height > 0) {
                size(key.width, key.height)
            }
            scale(Scale.FILL)
            crossfade(ModernTheme.ANIM_FAST_MS)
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
                    if (isLast) {
                        pendingKey = null
                        if (loadKey == null) {
                            loadKey = key
                        }
                        onReady?.invoke()
                        onReady = null
                    } else {
                        loadUrl(video, key, urls, index + 1, shown)
                    }
                },
                onSuccess = { request, result ->
                    val model = request.data
                    onStackColor?.let { callback ->
                        val bitmap = result.image.toBitmap()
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
                    markShown(key, model, result.dataSource, version)
                }
            )
        }
    }

    private fun markShown(key: LoadKey, model: Any?, dataSource: coil3.decode.DataSource, version: Long) {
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
        dispose()
        super.onDetachedFromWindow()
    }

    companion object {
        private val SIZE_BUCKETS = intArrayOf(360, 720, 1080, 1440, 1920, 2560)

        /**
         * No size: the source's own
         */
        internal const val SIZE_ORIGINAL = -1

        internal fun bucketSize(width: Int, height: Int): IntArray {
            if (width <= 0 || height <= 0) {
                return intArrayOf(SIZE_ORIGINAL, SIZE_ORIGINAL)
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
