package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.campsite1191.cove.R

internal object ActionHelpers {
    fun getIconHighlightColor(context: Context): Int {
        val outValue = TypedValue()
        if (context.theme.resolveAttribute(
                R.attr.playerControlsIconHighlightColor,
                outValue,
                true
            )
        ) {
            return outValue.data
        }
        return ContextCompat.getColor(context, R.color.player_icon_highlight_default)
    }

    fun getIconGrayedOutColor(context: Context): Int = ContextCompat.getColor(context, R.color.gray)

    fun createDrawable(context: Context, bitmapDrawable: BitmapDrawable?, bitmapColor: Int): BitmapDrawable? = bitmapDrawable?.let {
        createBitmap(it.bitmap, bitmapColor).toDrawable(context.resources)
    }

    fun createBitmap(bitmap: Bitmap, color: Int): Bitmap {
        val dst = bitmap.copy(requireNotNull(bitmap.config), true)
        val canvas = Canvas(dst)
        val paint = Paint()
        paint.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_ATOP)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return dst
    }
}
