package com.liskovsoft.smartyoutubetv2.tv.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition

/**
 * The avatar of a collaboration: its first two channels' as a group, as YouTube shows them. The first at the top start, the second
 * at the bottom end over it, with a gap cut around it. As big as the avatar of one channel, so the button it's on keeps its size.
 */
object ChannelAvatars {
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
    @JvmStatic
    fun loadGroup(context: Context, urls: List<String>, sizePx: Int, callback: Callback) {
        val avatarSize = Math.round(sizePx * AVATAR_FRACTION)
        val avatars = arrayOfNulls<Bitmap>(2)
        val pending = intArrayOf(2)

        for (i in 0..1) {
            val index = i

            Glide.with(context)
                .asBitmap()
                .load(urls[i])
                .circleCrop()
                .into(object : CustomTarget<Bitmap>(avatarSize, avatarSize) {
                    override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                        // Copied: Glide may reuse the bitmap of a target once it's cleared
                        avatars[index] = resource.copy(Bitmap.Config.ARGB_8888, false)
                        onLoaded()
                    }

                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        onLoaded()
                    }

                    override fun onLoadCleared(placeholder: Drawable?) {
                        // NOP: the avatar was copied
                    }

                    private fun onLoaded() {
                        pending[0]--
                        if (pending[0] == 0) {
                            callback.onReady(compose(context, avatars, sizePx, avatarSize))
                        }
                    }
                })
        }
    }

    /**
     * Without one of the two: the other as one channel's avatar
     */
    private fun compose(context: Context, avatars: Array<Bitmap?>, sizePx: Int, avatarSize: Int): Drawable? {
        if (avatars[0] == null && avatars[1] == null) {
            return null
        }

        val group = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(group)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (avatars[0] == null || avatars[1] == null) {
            canvas.drawBitmap((avatars[0] ?: avatars[1])!!, null, Rect(0, 0, sizePx, sizePx), paint)
            return BitmapDrawable(context.resources, group)
        }

        canvas.drawBitmap(avatars[0]!!, null, Rect(0, 0, avatarSize, avatarSize), paint)

        // The gap: cut out of the first avatar around the second
        val clear = Paint(Paint.ANTI_ALIAS_FLAG)
        clear.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        val center = sizePx - avatarSize / 2f
        canvas.drawCircle(center, center, avatarSize / 2f + Math.max(1f, sizePx * GAP_FRACTION), clear)

        canvas.drawBitmap(avatars[1]!!, null, Rect(sizePx - avatarSize, sizePx - avatarSize, sizePx, sizePx), paint)

        return BitmapDrawable(context.resources, group)
    }
}
