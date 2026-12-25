/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.campsite1191.cove.ui.mod.leanback.misc

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RestrictTo
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.models.ui.SeekBarSegment

/**
 * Replacement of SeekBar, has two bar heights and two thumb size when focused/not_focused.
 * The widget does not deal with KeyEvent, it's client's responsibility to set a key listener.
 * @hide
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class SeekBar(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /**
     * @hide
     */
    @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
    abstract class AccessibilitySeekListener {
        /**
         * Called to perform AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD
         */
        abstract fun onAccessibilitySeekForward(): Boolean

        /**
         * Called to perform AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD
         */
        abstract fun onAccessibilitySeekBackward(): Boolean

        /**
         * Touch event handling
         */
        abstract fun onAccessibilitySeekProgress(progress: Int): Boolean
    }

    private class SeekBarRectangle {
        val rect = RectF()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    }

    private val progressRect = RectF()
    private val secondProgressRect = RectF()
    private val backgroundRect = RectF()
    private val secondProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var progressValue = 0
    private var secondProgressValue = 0
    private var maxValue = 0
    private var knobx = 0

    private var activeRadius = 0
    private var barHeightValue = 0
    private var activeBarHeightValue = 0
    private val seekBarRectangles = ArrayList<SeekBarRectangle>()

    private var accessibilitySeekListener: AccessibilitySeekListener? = null

    init {
        setWillNotDraw(false)
        backgroundPaint.color = Color.GRAY
        secondProgressPaint.color = Color.LTGRAY
        progressPaint.color = Color.RED
        knobPaint.color = Color.WHITE
        barHeightValue = context.resources.getDimensionPixelSize(
            R.dimen.player_progress_default_height
        )
        activeBarHeightValue = context.resources.getDimensionPixelSize(
            R.dimen.player_progress_active_height
        )
        activeRadius = context.resources.getDimensionPixelSize(
            R.dimen.player_progress_active_radius
        )
    }

    /**
     * Set radius in pixels for thumb when SeekBar is focused.
     */
    fun updateActiveRadius(radius: Int) {
        activeRadius = radius
        calculate()
    }

    /**
     * Set color of the bar background (track).
     */
    fun updateTrackColor(color: Int) {
        backgroundPaint.color = color
        invalidate()
    }

    /**
     * Set horizontal bar height in pixels when SeekBar is not focused.
     */
    fun updateBarHeight(barHeight: Int) {
        barHeightValue = barHeight
        calculate()
    }

    /**
     * Set horizontal bar height in pixels when SeekBar is focused.
     */
    fun updateActiveBarHeight(activeBarHeight: Int) {
        activeBarHeightValue = activeBarHeight
        calculate()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        calculate()
        // calculateSegments();
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = if (isFocused) activeRadius else barHeightValue / 2
        canvas.drawRoundRect(backgroundRect, radius.toFloat(), radius.toFloat(), backgroundPaint)
        if (secondProgressRect.right > secondProgressRect.left) {
            canvas.drawRoundRect(secondProgressRect, radius.toFloat(), radius.toFloat(), secondProgressPaint)
        }
        canvas.drawRoundRect(progressRect, radius.toFloat(), radius.toFloat(), progressPaint)

        for (rectangle in seekBarRectangles) {
            canvas.drawRoundRect(rectangle.rect, radius.toFloat(), radius.toFloat(), rectangle.paint)
        }

        // Always the active radius: unfocused it would be a dot on the played segment
        canvas.drawCircle(knobx.toFloat(), (height / 2).toFloat(), activeRadius.toFloat(), knobPaint)
    }

    /**
     * Set progress within 0 and [getMax]
     */
    fun changeProgress(progress: Int) {
        var value = progress
        if (value > maxValue) {
            value = maxValue
        } else if (value < 0) {
            value = 0
        }
        progressValue = value
        calculate()
    }

    /**
     * Set secondary progress within 0 and [getMax]
     */
    fun updateSecondaryProgress(progress: Int) {
        var value = progress
        if (value > maxValue) {
            value = maxValue
        } else if (value < 0) {
            value = 0
        }
        secondProgressValue = value
        calculate()
    }

    /**
     * Get progress within 0 and [getMax]
     */
    val progressProp: Int get() = progressValue

    /**
     * Get secondary progress within 0 and [getMax]
     */
    val secondProgress: Int get() = secondProgressValue

    /**
     * Get max value.
     */
    val max: Int get() = maxValue

    /**
     * Set max value.
     */
    fun updateMax(max: Int) {
        maxValue = max
        calculate()
    }

    /**
     * Set color for progress.
     */
    fun updateProgressColor(color: Int) {
        progressPaint.color = color
    }

    /**
     * Set color for the knob.
     */
    fun updateKnobColor(color: Int) {
        knobPaint.color = color
        invalidate()
    }

    /**
     * Set color for second progress which is usually for buffering indication.
     */
    fun updateSecondaryProgressColor(color: Int) {
        secondProgressPaint.color = color
    }

    /**
     * Set color for second progress which is usually for buffering indication.
     */
    val secondaryProgressColor: Int get() = secondProgressPaint.color

    private fun calculate() {
        val barHeight = if (isFocused) activeBarHeightValue else barHeightValue

        val viewWidth = width
        val viewHeight = height
        val verticalPadding = (viewHeight - barHeight) / 2

        backgroundRect.set(
            (barHeightValue / 2).toFloat(),
            verticalPadding.toFloat(),
            (viewWidth - barHeightValue / 2).toFloat(),
            (viewHeight - verticalPadding).toFloat()
        )

        val radius = if (isFocused) activeRadius else barHeightValue / 2
        val progressWidth = viewWidth - radius * 2
        val progressPixels = progressValue / maxValue.toFloat() * progressWidth
        progressRect.set(
            (barHeightValue / 2).toFloat(),
            verticalPadding.toFloat(),
            barHeightValue / 2 + progressPixels,
            (viewHeight - verticalPadding).toFloat()
        )

        val secondProgressPixels = secondProgressValue / maxValue.toFloat() * progressWidth
        secondProgressRect.set(
            progressRect.right,
            verticalPadding.toFloat(),
            barHeightValue / 2 + secondProgressPixels,
            (viewHeight - verticalPadding).toFloat()
        )

        knobx = radius + progressPixels.toInt()

        for (seekBarRectangle in seekBarRectangles) {
            seekBarRectangle.rect.set(
                seekBarRectangle.rect.left,
                verticalPadding.toFloat(),
                seekBarRectangle.rect.right,
                (viewHeight - verticalPadding).toFloat()
            )
        }

        invalidate()
    }

    override fun getAccessibilityClassName(): CharSequence = SeekBar::class.java.name

    fun updateAccessibilitySeekListener(listener: AccessibilitySeekListener?) {
        accessibilitySeekListener = listener
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val listener = accessibilitySeekListener
        if (listener != null) {
            when (action) {
                AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD -> return listener.onAccessibilitySeekForward()
                AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD -> return listener.onAccessibilitySeekBackward()
            }
        }
        return super.performAccessibilityAction(action, arguments)
    }

    fun updateSegments(segments: List<SeekBarSegment>?) {
        calculateSegments(segments)
    }

    private fun calculateSegments(segments: List<SeekBarSegment>?) {
        if (segments == null) {
            seekBarRectangles.clear()
            // invalidate();
            return
        }

        val barHeight = if (isFocused) activeBarHeightValue else barHeightValue

        val viewWidth = width
        val viewHeight = height
        val verticalPadding = (viewHeight - barHeight) / 2

        // val radius = if (isFocused) mActiveRadius else mBarHeight / 2
        // val progressWidth = viewWidth - radius * 2

        for (segment in segments) {
            if (segment.endProgress < 0 || segment.startProgress < 0 || segment.startProgress >= 1) {
                continue
            }

            if (segment.endProgress > 1) {
                segment.endProgress = 1f
            }

            var rightPixels = segment.endProgress * viewWidth
            val leftPixels = segment.startProgress * viewWidth

            // Bookmark segment (1px width) fix
            val bookmarkWidth = barHeightValue / 2f
            if (rightPixels - leftPixels < bookmarkWidth) {
                rightPixels += bookmarkWidth
            }

            val rect = SeekBarRectangle()
            rect.rect.set(leftPixels, verticalPadding.toFloat(), rightPixels, (viewHeight - verticalPadding).toFloat())
            rect.paint.color = segment.color
            seekBarRectangles.add(rect)
        }

        // invalidate();
    }

    // Touch interceptor

    private var scaledTouchSlop = 0
    private var paddingLeft = 0
    private var paddingRight = 0
    private var touchProgressOffset = 0
    private var touchDownX = 0f
    private var isDragging = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.x
                startDrag(event)
            }

            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    trackTouchEvent(event)
                } else {
                    val x = event.x
                    if (Math.abs(x - touchDownX) > scaledTouchSlop) {
                        startDrag(event)
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    trackTouchEvent(event)
                    onStopTrackingTouch()
                    isPressed = false
                } else {
                    // Touch up when we never crossed the touch slop threshold should
                    // be interpreted as a tap-seek to that location.
                    onStartTrackingTouch()
                    trackTouchEvent(event)
                    onStopTrackingTouch()
                }
                // ProgressBar doesn't know to repaint the thumb drawable
                // in its inactive state when the touch stops (because the
                // value has not apparently changed)
                invalidate()
            }

            MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    onStopTrackingTouch()
                    isPressed = false
                }
                invalidate() // see above explanation
            }
        }
        return true
    }

    private fun startDrag(event: MotionEvent) {
        isPressed = true

        onStartTrackingTouch()
        trackTouchEvent(event)
        attemptClaimDrag()
    }

    private fun setHotspot(x: Float, y: Float) {
        val bg = background
        if (bg != null) {
            bg.setHotspot(x, y)
        }
    }

    private fun trackTouchEvent(event: MotionEvent) {
        val x = Math.round(event.x)
        val y = Math.round(event.y)
        val viewWidth = width
        val availableWidth = viewWidth

        val scale: Float
        var progress = 0.0f
        if (x < paddingLeft) {
            scale = 0.0f
        } else if (x > viewWidth - paddingRight) {
            scale = 1.0f
        } else {
            scale = (x - paddingLeft) / availableWidth.toFloat()
            progress = touchProgressOffset.toFloat()
        }

        val range = max - min
        progress += scale * range + min

        setHotspot(x.toFloat(), y.toFloat())
        changeProgress(Math.round(progress))
        accessibilitySeekListener?.onAccessibilitySeekProgress(progressValue)
    }

    /**
     * Tries to claim the user's drag motion, and requests disallowing any
     * ancestors from stealing events in the drag.
     */
    private fun attemptClaimDrag() {
        // if (mParent != null) {
        //    mParent.requestDisallowInterceptTouchEvent(true);
        // }
    }

    /**
     * This is called when the user has started touching this widget.
     */
    private fun onStartTrackingTouch() {
        isDragging = true
    }

    /**
     * This is called when the user either releases his touch or the touch is
     * canceled.
     */
    private fun onStopTrackingTouch() {
        isDragging = false
    }

    @get:Synchronized
    val min: Int get() = 0
}
