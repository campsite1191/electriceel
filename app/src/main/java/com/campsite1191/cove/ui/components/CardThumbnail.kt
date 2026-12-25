package com.campsite1191.cove.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.get
import androidx.core.graphics.scale
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Scale
import coil3.toBitmap
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.components.VideoCardKinds
import com.campsite1191.cove.util.ImageRefresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object CardThumbnails {
    private val SIZE_BUCKETS = intArrayOf(360, 720, 1080, 1440, 1920, 2560)

    /**
     * No size: the source's own
     */
    const val SIZE_ORIGINAL = -1

    fun bucketSize(width: Int, height: Int): IntArray {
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

/**
 * Thumbnail of a Compose Cove card, drawn in Compose through Coil: the same fallbacks, size
 * buckets, image refresh and playlist stack coloring as VideoCardView's card presenter. The image
 * shown before a reload stays underneath until the new one arrives.
 */
@Composable
internal fun CardThumbnail(
    video: Video,
    imageUrl: String?,
    widthPx: Int,
    heightPx: Int,
    kind: Int,
    onStackColor: ((Int) -> Unit)?,
    onReady: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onDominantColor: ((Color) -> Unit)? = null
) {
    if (kind == VideoCardKinds.KIND_TAB) {
        return
    }

    val context = LocalContext.current
    val urls = remember(imageUrl, video.cardImageUrl, video.videoId) {
        CardImages.imageUrlsValue.get(video.altCardImageUrl, imageUrl, video.cardImageUrl, video.videoId)
    }
    var index by remember(imageUrl, video.cardImageUrl, video.videoId) { mutableIntStateOf(0) }
    var reloadToken by remember(imageUrl, video.cardImageUrl, video.videoId) { mutableIntStateOf(0) }
    var lastPainter by remember { mutableStateOf<Painter?>(null) }
    var readyReported by remember { mutableStateOf(false) }
    val bucket = remember(widthPx, heightPx) { CardThumbnails.bucketSize(widthPx, heightPx) }
    val url = urls.getOrNull(index.coerceAtMost(urls.lastIndex))

    if (url == null) {
        LaunchedEffect(Unit) {
            if (!readyReported) {
                readyReported = true
                onReady?.invoke()
            }
        }
        return
    }

    val version = remember(url, reloadToken) { ImageRefresh.getVersion(context, url) }
    val request = remember(url, version, bucket[0], bucket[1]) {
        ImageRequest.Builder(context)
            .data(url)
            .apply {
                if (bucket[0] > 0 && bucket[1] > 0) {
                    size(bucket[0], bucket[1])
                }
                scale(Scale.FILL)
                crossfade(Theme.ANIM_FAST_MS)
                if (version != 0L) {
                    memoryCacheKeyExtra(ImageRefresh.VERSION_KEY, ImageRefresh.getVersionKey(version))
                    diskCacheKey(ImageRefresh.getDiskCacheKey(url, version))
                }
            }
            .build()
    }

    val painter = rememberAsyncImagePainter(
        model = request,
        contentScale = ContentScale.Crop
    )
    val state by painter.state.collectAsState()

    LaunchedEffect(state, url, index) {
        val current = state
        val result = when (current) {
            is AsyncImagePainter.State.Success -> current.result
            is AsyncImagePainter.State.Error -> current.result
            else -> return@LaunchedEffect
        }
        if (result.request.data != url) {
            return@LaunchedEffect
        }

        when (current) {
            is AsyncImagePainter.State.Success -> {
                lastPainter = current.painter
                if (!readyReported) {
                    readyReported = true
                    onReady?.invoke()
                }
                if (onStackColor != null || onDominantColor != null) {
                    val imageBitmap = current.result.image.toBitmap()
                    val sampled = withContext(Dispatchers.Default) {
                        val bitmap = if (imageBitmap.config == android.graphics.Bitmap.Config.HARDWARE) {
                            imageBitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                        } else {
                            imageBitmap
                        }
                        if (bitmap != null && !bitmap.isRecycled) {
                            val pixel = bitmap.scale(1, 1)
                            pixel[0, 0]
                        } else {
                            null
                        }
                    }
                    if (sampled != null) {
                        val darken = 0.6f
                        onStackColor?.invoke(
                            android.graphics.Color.rgb(
                                (android.graphics.Color.red(sampled) * darken).toInt(),
                                (android.graphics.Color.green(sampled) * darken).toInt(),
                                (android.graphics.Color.blue(sampled) * darken).toInt()
                            )
                        )
                        onDominantColor?.invoke(Color(sampled))
                    }
                }
                ImageRefresh.onShown(context, current.result.request.data, version, current.result.dataSource) {
                    reloadToken++
                }
            }

            is AsyncImagePainter.State.Error -> {
                val model = current.result.request.data
                if (model is String && CardImages.isNotFound(current.result.throwable)) {
                    CardImages.imageUrlsValue.markMissing(model)
                }
                if (index < urls.lastIndex) {
                    index++
                } else if (!readyReported) {
                    readyReported = true
                    onReady?.invoke()
                }
            }

            else -> Unit
        }
    }

    Box(modifier = modifier) {
        lastPainter?.let { shown ->
            Image(
                painter = shown,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
