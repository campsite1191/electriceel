package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * TV-friendly gradient slider controlled via D-pad Left/Right or pointer drag.
 */
class GradientSliderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    interface OnValueChangedListener {
        fun onValueChanged(value: Int, fromUser: Boolean)
    }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val focusRingPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackRect = RectF()
    private val focusRect = RectF()
    private var sliderMin = 0
    private var sliderMax = 100
    private var sliderStep = 5
    private var currentValue = 50
    private var gradientColorList: IntArray? = null
    private var currentAccent = 0xFF5865F2.toInt()
    private var isLightMode = false
    private var listener: OnValueChangedListener? = null

    init {
        isFocusable = true
        isFocusableInTouchMode = true

        val dp = context.resources.displayMetrics.density
        thumbBorderPaint.style = Paint.Style.STROKE
        thumbBorderPaint.strokeWidth = 2f * dp
        focusRingPaint.style = Paint.Style.STROKE
        focusRingPaint.strokeWidth = 2f * dp
    }

    fun setOnValueChangedListener(listener: OnValueChangedListener?) {
        this.listener = listener
    }

    fun setRange(min: Int, max: Int, step: Int) {
        sliderMin = min
        sliderMax = max(min + 1, max)
        sliderStep = max(1, step)
        currentValue = clampValue(currentValue)
        invalidate()
    }

    fun setValue(value: Int) {
        val clamped = clampValue(value)
        if (clamped != currentValue) {
            currentValue = clamped
            invalidate()
        }
    }

    fun getValue(): Int = currentValue

    fun setGradientColors(colors: IntArray?) {
        gradientColorList = colors
        rebuildShader()
        invalidate()
    }

    fun setAccentColor(accentColor: Int) {
        currentAccent = accentColor
        invalidate()
    }

    fun setLightMode(lightMode: Boolean) {
        isLightMode = lightMode
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShader()
    }

    private fun rebuildShader() {
        val colors = gradientColorList
        if (width <= 0 || colors == null || colors.size < 2) {
            trackPaint.shader = null
            return
        }
        val pad = resources.displayMetrics.density * 10f
        trackPaint.shader = LinearGradient(
            pad, 0f, max(pad + 1f, width - pad), 0f,
            colors, null, Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width
        val h = height
        if (w <= 0 || h <= 0) {
            return
        }

        val dp = resources.displayMetrics.density
        val hPad = 10f * dp
        val trackHeight = 10f * dp
        val cy = h / 2f
        trackRect.set(hPad, cy - trackHeight / 2f, w - hPad, cy + trackHeight / 2f)

        val ratio = (currentValue - sliderMin) / (sliderMax - sliderMin).toFloat()
        val thumbX = trackRect.left + ratio * trackRect.width()

        val colors = gradientColorList
        if (colors != null && colors.size >= 2) {
            canvas.drawRoundRect(trackRect, trackHeight / 2f, trackHeight / 2f, trackPaint)
        } else {
            trackPaint.color = if (isLightMode) 0x26000000 else 0x2FFFFFFF
            canvas.drawRoundRect(trackRect, trackHeight / 2f, trackHeight / 2f, trackPaint)

            fillPaint.color = currentAccent
            val fill = RectF(trackRect.left, trackRect.top, thumbX, trackRect.bottom)
            canvas.drawRoundRect(fill, trackHeight / 2f, trackHeight / 2f, fillPaint)
        }

        if (hasFocus()) {
            focusRect.set(
                trackRect.left - 3f * dp, trackRect.top - 3f * dp,
                trackRect.right + 3f * dp, trackRect.bottom + 3f * dp,
            )
            focusRingPaint.color = if (isLightMode) 0xFF0F0F0F.toInt() else Color.WHITE
            val ringRadius = (trackHeight + 6f * dp) / 2f
            canvas.drawRoundRect(focusRect, ringRadius, ringRadius, focusRingPaint)
        }

        val thumbRadius = if (hasFocus()) 9f * dp else 7f * dp
        thumbPaint.color = if (hasFocus()) {
            if (isLightMode) 0xFF0F0F0F.toInt() else Color.WHITE
        } else {
            currentAccent
        }
        thumbBorderPaint.color = if (isLightMode) Color.WHITE else 0xFF141414.toInt()
        canvas.drawCircle(thumbX, cy, thumbRadius, thumbPaint)
        canvas.drawCircle(thumbX, cy, thumbRadius, thumbBorderPaint)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            updateValueFromUser(currentValue - sliderStep)
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            updateValueFromUser(currentValue + sliderStep)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) {
            return false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    requestFocus()
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                val dp = resources.displayMetrics.density
                val hPad = 10f * dp
                val span = max(1f, width - 2f * hPad)
                val ratio = max(0f, min(1f, (event.x - hPad) / span))
                updateValueFromUser((sliderMin + ratio * (sliderMax - sliderMin)).roundToInt())
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            else -> return super.onTouchEvent(event)
        }
    }

    private fun updateValueFromUser(candidate: Int) {
        val clamped = clampValue(candidate)
        if (clamped != currentValue) {
            currentValue = clamped
            invalidate()
            listener?.onValueChanged(currentValue, true)
        }
    }

    private fun clampValue(value: Int): Int = max(sliderMin, min(sliderMax, value))
}
