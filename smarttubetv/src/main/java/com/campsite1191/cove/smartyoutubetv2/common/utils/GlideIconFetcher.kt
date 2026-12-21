package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.content.Context
import android.graphics.drawable.Drawable
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import java.util.concurrent.atomic.AtomicInteger

class GlideIconFetcher private constructor() {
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

                Glide.with(context)
                    .load(url)
                    .circleCrop()
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .skipMemoryCache(true)
                    .into(object : CustomTarget<Drawable>() {
                        override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                            result[index] = resource

                            if (counter.incrementAndGet() == iconUrls.size) {
                                onFetch.onDone(result)
                            }
                        }

                        override fun onLoadFailed(errorDrawable: Drawable?) {
                            // null is fine for failed loads
                            result[index] = null

                            if (counter.incrementAndGet() == iconUrls.size) {
                                onFetch.onDone(result)
                            }
                        }

                        override fun onLoadCleared(placeholder: Drawable?) {
                            // optional cleanup
                        }
                    })
            }
        }
    }
}
