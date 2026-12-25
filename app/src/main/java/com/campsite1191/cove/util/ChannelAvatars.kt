package com.campsite1191.cove.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.drawable.toDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.toBitmap
import coil3.transform.CircleCropTransformation

/**
 * The avatar of a collaboration: its first two channels' as a group, as YouTube shows them. The first at the top start, the second
 * at the bottom end over it, with a gap cut around it. As big as the avatar of one channel, so the button it's on keeps its size.
 */
internal object ChannelAvatars {
    // Of the group's size: each avatar's, and the gap around the second one
    private const val AVATAR_FRACTION = 0.68f
    private const val GAP_FRACTION = 0.06f

    fun interface Callback {
        /**
         * On the main thread. Null when neither avatar loaded.
         */
        fun onReady(avatar: Drawable?)
    }

    /**
     * @param urls the channels' avatars, the first two are used
     * @param sizePx the group's width and height
     */
    fun loadGroup(context: Context, urls: List<String>, sizePx: Int, callback: Callback) {
        val avatarSize = Math.round(sizePx * AVATAR_FRACTION)
        val avatars = arrayOfNulls<Bitmap>(2)
        val pending = intArrayOf(2)

        for (i in 0..1) {
            val index = i

            fun onLoaded() {
                pending[0]--
                if (pending[0] == 0) {
                    callback.onReady(compose(context, avatars, sizePx, avatarSize))
                }
            }

            context.imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(urls[i])
                    .size(avatarSize, avatarSize)
                    .transformations(CircleCropTransformation())
                    .target(
                        onSuccess = { image ->
                            // Copied: Coil may reuse the bitmap of a target once it's cleared
                            avatars[index] = image.toBitmap().copy(Bitmap.Config.ARGB_8888, false)
                            onLoaded()
                        },
                        onError = { onLoaded() }
                    )
                    .build()
            )
        }
    }

    /**
     * Without one of the two: the other as one channel's avatar
     */
    private fun compose(context: Context, avatars: Array<Bitmap?>, sizePx: Int, avatarSize: Int): Drawable? {
        val first = avatars[0]
        val second = avatars[1]

        if (first == null && second == null) {
            return null
        }

        val group = createBitmap(sizePx, sizePx)
        val canvas = Canvas(group)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (first == null || second == null) {
            canvas.drawBitmap(first ?: second ?: return null, null, Rect(0, 0, sizePx, sizePx), paint)
            return group.toDrawable(context.resources)
        }

        canvas.drawBitmap(first, null, Rect(0, 0, avatarSize, avatarSize), paint)

        // The gap: cut out of the first avatar around the second
        val clear = Paint(Paint.ANTI_ALIAS_FLAG)
        clear.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        val center = sizePx - avatarSize / 2f
        canvas.drawCircle(center, center, avatarSize / 2f + Math.max(1f, sizePx * GAP_FRACTION), clear)

        canvas.drawBitmap(second, null, Rect(sizePx - avatarSize, sizePx - avatarSize, sizePx, sizePx), paint)

        return group.toDrawable(context.resources)
    }
}
