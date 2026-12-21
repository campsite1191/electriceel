package com.campsite1191.cove.util

import android.content.Context
import android.graphics.drawable.Drawable
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.CircleCropTransformation
import java.util.concurrent.atomic.AtomicInteger

class IconFetcher private constructor() {
    fun interface Callback {
        fun onDone(icons: MutableList<Drawable?>?)
    }

    companion object {
        @JvmStatic
        fun fetchDrawables(context: Context, iconUrls: List<String?>?, onFetch: Callback) {
            if (iconUrls == null || iconUrls.isEmpty()) {
                onFetch.onDone(null)
                return
            }

            val result: MutableList<Drawable?> = ArrayList(iconUrls.size)
            val counter = AtomicInteger(0)

            // pre-fill to keep ordering
            for (i in iconUrls.indices) {
                result.add(null)
            }

            for (i in iconUrls.indices) {
                val index = i
                val url = iconUrls[i]

                if (url == null) {
                    result[index] = null

                    // Every url null (accounts without avatars): no load will ever call back
                    if (counter.incrementAndGet() == iconUrls.size) {
                        onFetch.onDone(result)
                    }
                    continue
                }

                context.imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(Size.ORIGINAL)
                        .transformations(CircleCropTransformation())
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .target(
                            onSuccess = { image ->
                                result[index] = image.asDrawable(context.resources)

                                if (counter.incrementAndGet() == iconUrls.size) {
                                    onFetch.onDone(result)
                                }
                            },
                            onError = {
                                // null is fine for failed loads
                                result[index] = null

                                if (counter.incrementAndGet() == iconUrls.size) {
                                    onFetch.onDone(result)
                                }
                            }
                        )
                        .build()
                )
            }
        }
    }
}
