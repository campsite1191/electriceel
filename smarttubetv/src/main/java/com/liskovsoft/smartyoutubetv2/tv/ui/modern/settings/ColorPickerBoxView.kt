package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 2D Saturation x Brightness/Value color gradient square for the custom theme picker.
 */
class ColorPickerBoxView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    interface OnSatValChangedListener {
        fun onSatValChanged(saturation: Float, value: Float)
    }

    private val huePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var hue = 235f
    private var sat = 0.64f
    private var value = 0.95f
    private val radius: Float
    private var listener: OnSatValChangedListener? = null

    init {
        val dp = context.resources.displayMetrics.density
        radius = 10f * dp

        borderPaint.style = Paint.Style.STROKE
        borderPaint.strokeWidth = 1.5f * dp
        borderPaint.color = 0x33FFFFFF

        thumbOuterPaint.style = Paint.Style.STROKE
        thumbOuterPaint.strokeWidth = 2.5f * dp
        thumbOuterPaint.color = Color.WHITE

        thumbInnerPaint.style = Paint.Style.FILL
    }

    fun setOnSatValChangedListener(listener: OnSatValChangedListener?) {
        this.listener = listener
    }

    fun setBorderColor(color: Int) {
        borderPaint.color = color
        invalidate()
    }

    fun setHsv(hue: Float, sat: Float, value: Float) {
        val clampedHue = ((hue % 360f) + 360f) % 360f
        val clampedSat = max(0f, min(1f, sat))
        val clampedVal = max(0f, min(1f, value))

        val hueChanged = abs(clampedHue - this.hue) > 0.01f
        this.hue = clampedHue
        this.sat = clampedSat
        this.value = clampedVal

        if (hueChanged) {
            rebuildHorizontalShader()
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        rebuildHorizontalShader()
        darkOverlayPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.TRANSPARENT, Color.BLACK,
            Shader.TileMode.CLAMP,
        )
    }

    private fun rebuildHorizontalShader() {
        if (width <= 0) {
            return
        }
        val pureHue = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
        huePaint.shader = LinearGradient(
            0f, 0f, width.toFloat(), 0f,
            Color.WHITE, pureHue,
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) {
            return
        }

        canvas.drawRoundRect(rect, radius, radius, huePaint)
        canvas.drawRoundRect(rect, radius, radius, darkOverlayPaint)
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        val dp = resources.displayMetrics.density
        val cx = sat * width
        val cy = (1f - value) * height
        val thumbRadius = 7f * dp

        thumbInnerPaint.color = Color.HSVToColor(floatArrayOf(hue, sat, value))
        canvas.drawCircle(cx, cy, thumbRadius, thumbInnerPaint)
        canvas.drawCircle(cx, cy, thumbRadius, thumbOuterPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) {
            return false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                val w = max(1f, width.toFloat())
                val h = max(1f, height.toFloat())
                val s = max(0f, min(1f, event.x / w))
                val v = max(0f, min(1f, 1f - event.y / h))
                sat = s
                value = v
                invalidate()
                listener?.onSatValChanged(s, v)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            else -> return super.onTouchEvent(event)
        }
    }
}
