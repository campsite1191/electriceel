package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context
import android.content.res.TypedArray
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.core.content.ContextCompat
import com.liskovsoft.smartyoutubetv2.tv.R

object ActionHelpers {
    @JvmStatic
    fun getIconHighlightColor(context: Context): Int {
        val outValue = TypedValue()
        if (context.theme.resolveAttribute(
                androidx.leanback.R.attr.playbackControlsIconHighlightColor,
                outValue, true
            )
        ) {
            return outValue.data
        }
        return ContextCompat.getColor(context, androidx.leanback.R.color.lb_playback_icon_highlight_no_theme)
    }

    @JvmStatic
    fun getIconGrayedOutColor(context: Context): Int {
        return ContextCompat.getColor(context, R.color.gray)
    }

    @JvmStatic
    fun createDrawable(context: Context, bitmapDrawable: BitmapDrawable?, bitmapColor: Int): BitmapDrawable? =
        bitmapDrawable?.let {
            BitmapDrawable(context.resources, createBitmap(it.bitmap, bitmapColor))
        }

    @JvmStatic
    fun createBitmap(bitmap: Bitmap, color: Int): Bitmap {
        val dst = bitmap.copy(bitmap.config!!, true)
        val canvas = Canvas(dst)
        val paint = Paint()
        paint.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_ATOP)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return dst
    }

    @JvmStatic
    fun getStyledDrawable(context: Context, index: Int): Drawable? {
        val outValue = TypedValue()
        if (!context.theme.resolveAttribute(
                androidx.leanback.R.attr.playbackControlsActionIcons, outValue, false
            )
        ) {
            return null
        }
        val array: TypedArray = context.theme.obtainStyledAttributes(
            outValue.data,
            androidx.leanback.R.styleable.lbPlaybackControlsActionIcons
        )
        val drawable = array.getDrawable(index)
        array.recycle()
        return drawable
    }
}
