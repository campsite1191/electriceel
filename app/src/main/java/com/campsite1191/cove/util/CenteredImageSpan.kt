package com.campsite1191.cove.util

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.text.style.ReplacementSpan
import androidx.core.graphics.withSave

class CenteredImageSpan(drawable: Drawable) : ReplacementSpan() {
    private val drawable: Drawable = drawable.mutate()
    private var height: Int = 0

    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
        val fontMetrics = paint.fontMetricsInt

        val textHeight = fontMetrics.descent - fontMetrics.ascent
        val targetHeight = Math.round(textHeight * SCALE)

        val intrinsicW = drawable.intrinsicWidth
        val intrinsicH = drawable.intrinsicHeight

        val scale = targetHeight.toFloat() / intrinsicH.toFloat()

        val width = (intrinsicW * scale).toInt()
        height = targetHeight

        drawable.setBounds(0, 0, width, height)

        // IMPORTANT: do NOT modify fm (keeps text layout stable)
        // if (fm != null) {
        //    fm.ascent = fontMetrics.ascent;
        //    fm.descent = fontMetrics.descent;
        //    fm.top = fontMetrics.top;
        //    fm.bottom = fontMetrics.bottom;
        // }

        return width
    }

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        canvas.withSave {
            val transY = top + (bottom - top - height) / 2

            translate(x, transY.toFloat())
            drawable.draw(this)
        }
    }

    companion object {
        private const val SCALE = 1.1f
    }
}
