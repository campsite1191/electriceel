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
import android.os.Build
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RestrictTo
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment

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

    private val mProgressRect = RectF()
    private val mSecondProgressRect = RectF()
    private val mBackgroundRect = RectF()
    private val mSecondProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mKnobPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var mProgress = 0
    private var mSecondProgress = 0
    private var mMax = 0
    private var mKnobx = 0

    private var mActiveRadius = 0
    private var mBarHeight = 0
    private var mActiveBarHeight = 0
    private val mSeekBarRectangles = ArrayList<SeekBarRectangle>()

    private var mAccessibilitySeekListener: AccessibilitySeekListener? = null

    init {
        setWillNotDraw(false)
        mBackgroundPaint.color = Color.GRAY
        mSecondProgressPaint.color = Color.LTGRAY
        mProgressPaint.color = Color.RED
        mKnobPaint.color = Color.WHITE
        mBarHeight = context.resources.getDimensionPixelSize(
            androidx.leanback.R.dimen.lb_playback_transport_progressbar_bar_height
        )
        mActiveBarHeight = context.resources.getDimensionPixelSize(
            androidx.leanback.R.dimen.lb_playback_transport_progressbar_active_bar_height
        )
        mActiveRadius = context.resources.getDimensionPixelSize(
            androidx.leanback.R.dimen.lb_playback_transport_progressbar_active_radius
        )
    }

    /**
     * Set radius in pixels for thumb when SeekBar is focused.
     */
    fun setActiveRadius(radius: Int) {
        mActiveRadius = radius
        calculate()
    }

    /**
     * Set color of the bar background (track).
     */
    fun setTrackColor(color: Int) {
        mBackgroundPaint.color = color
        invalidate()
    }

    /**
     * Set horizontal bar height in pixels when SeekBar is not focused.
     */
    fun setBarHeight(barHeight: Int) {
        mBarHeight = barHeight
        calculate()
    }

    /**
     * Set horizontal bar height in pixels when SeekBar is focused.
     */
    fun setActiveBarHeight(activeBarHeight: Int) {
        mActiveBarHeight = activeBarHeight
        calculate()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        calculate()
        //calculateSegments();
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = if (isFocused) mActiveRadius else mBarHeight / 2
        canvas.drawRoundRect(mBackgroundRect, radius.toFloat(), radius.toFloat(), mBackgroundPaint)
        if (mSecondProgressRect.right > mSecondProgressRect.left) {
            canvas.drawRoundRect(mSecondProgressRect, radius.toFloat(), radius.toFloat(), mSecondProgressPaint)
        }
        canvas.drawRoundRect(mProgressRect, radius.toFloat(), radius.toFloat(), mProgressPaint)

        for (rectangle in mSeekBarRectangles) {
            canvas.drawRoundRect(rectangle.rect, radius.toFloat(), radius.toFloat(), rectangle.paint)
        }

        // Always the active radius: unfocused it would be a dot on the played segment
        canvas.drawCircle(mKnobx.toFloat(), (height / 2).toFloat(), mActiveRadius.toFloat(), mKnobPaint)
    }

    /**
     * Set progress within 0 and [getMax]
     */
    fun setProgress(progress: Int) {
        var value = progress
        if (value > mMax) {
            value = mMax
        } else if (value < 0) {
            value = 0
        }
        mProgress = value
        calculate()
    }

    /**
     * Set secondary progress within 0 and [getMax]
     */
    fun setSecondaryProgress(progress: Int) {
        var value = progress
        if (value > mMax) {
            value = mMax
        } else if (value < 0) {
            value = 0
        }
        mSecondProgress = value
        calculate()
    }

    /**
     * Get progress within 0 and [getMax]
     */
    fun getProgress(): Int {
        return mProgress
    }

    /**
     * Get secondary progress within 0 and [getMax]
     */
    fun getSecondProgress(): Int {
        return mSecondProgress
    }

    /**
     * Get max value.
     */
    fun getMax(): Int {
        return mMax
    }

    /**
     * Set max value.
     */
    fun setMax(max: Int) {
        mMax = max
        calculate()
    }

    /**
     * Set color for progress.
     */
    fun setProgressColor(color: Int) {
        mProgressPaint.color = color
    }

    /**
     * Set color for the knob.
     */
    fun setKnobColor(color: Int) {
        mKnobPaint.color = color
        invalidate()
    }

    /**
     * Set color for second progress which is usually for buffering indication.
     */
    fun setSecondaryProgressColor(color: Int) {
        mSecondProgressPaint.color = color
    }

    /**
     * Set color for second progress which is usually for buffering indication.
     */
    fun getSecondaryProgressColor(): Int {
        return mSecondProgressPaint.color
    }

    private fun calculate() {
        val barHeight = if (isFocused) mActiveBarHeight else mBarHeight

        val viewWidth = width
        val viewHeight = height
        val verticalPadding = (viewHeight - barHeight) / 2

        mBackgroundRect.set(
            (mBarHeight / 2).toFloat(), verticalPadding.toFloat(),
            (viewWidth - mBarHeight / 2).toFloat(), (viewHeight - verticalPadding).toFloat()
        )

        val radius = if (isFocused) mActiveRadius else mBarHeight / 2
        val progressWidth = viewWidth - radius * 2
        val progressPixels = mProgress / mMax.toFloat() * progressWidth
        mProgressRect.set(
            (mBarHeight / 2).toFloat(), verticalPadding.toFloat(), mBarHeight / 2 + progressPixels,
            (viewHeight - verticalPadding).toFloat()
        )

        val secondProgressPixels = mSecondProgress / mMax.toFloat() * progressWidth
        mSecondProgressRect.set(
            mProgressRect.right, verticalPadding.toFloat(),
            mBarHeight / 2 + secondProgressPixels, (viewHeight - verticalPadding).toFloat()
        )

        mKnobx = radius + progressPixels.toInt()

        for (seekBarRectangle in mSeekBarRectangles) {
            seekBarRectangle.rect.set(
                seekBarRectangle.rect.left, verticalPadding.toFloat(),
                seekBarRectangle.rect.right, (viewHeight - verticalPadding).toFloat()
            )
        }

        invalidate()
    }

    override fun getAccessibilityClassName(): CharSequence {
        return SeekBar::class.java.name
    }

    fun setAccessibilitySeekListener(listener: AccessibilitySeekListener?) {
        mAccessibilitySeekListener = listener
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val listener = mAccessibilitySeekListener
        if (listener != null) {
            when (action) {
                AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD -> return listener.onAccessibilitySeekForward()
                AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD -> return listener.onAccessibilitySeekBackward()
            }
        }
        return super.performAccessibilityAction(action, arguments)
    }

    fun setSegments(segments: List<SeekBarSegment>?) {
        calculateSegments(segments)
    }

    private fun calculateSegments(segments: List<SeekBarSegment>?) {
        if (segments == null) {
            mSeekBarRectangles.clear()
            //invalidate();
            return
        }

        val barHeight = if (isFocused) mActiveBarHeight else mBarHeight

        val viewWidth = width
        val viewHeight = height
        val verticalPadding = (viewHeight - barHeight) / 2

        //val radius = if (isFocused) mActiveRadius else mBarHeight / 2
        //val progressWidth = viewWidth - radius * 2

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
            val bookmarkWidth = mBarHeight / 2f
            if (rightPixels - leftPixels < bookmarkWidth) {
                rightPixels += bookmarkWidth
            }

            val rect = SeekBarRectangle()
            rect.rect.set(leftPixels, verticalPadding.toFloat(), rightPixels, (viewHeight - verticalPadding).toFloat())
            rect.paint.color = segment.color
            mSeekBarRectangles.add(rect)
        }

        //invalidate();
    }

    // Touch interceptor

    private var mScaledTouchSlop = 0
    private var mPaddingLeft = 0
    private var mPaddingRight = 0
    private var mTouchProgressOffset = 0
    private var mTouchDownX = 0f
    private var mIsDragging = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                mTouchDownX = event.x
                startDrag(event)
            }

            MotionEvent.ACTION_MOVE -> {
                if (mIsDragging) {
                    trackTouchEvent(event)
                } else {
                    val x = event.x
                    if (Math.abs(x - mTouchDownX) > mScaledTouchSlop) {
                        startDrag(event)
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                if (mIsDragging) {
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
                if (mIsDragging) {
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
        if (Build.VERSION.SDK_INT < 21) {
            return
        }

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
        if (x < mPaddingLeft) {
            scale = 0.0f
        } else if (x > viewWidth - mPaddingRight) {
            scale = 1.0f
        } else {
            scale = (x - mPaddingLeft) / availableWidth.toFloat()
            progress = mTouchProgressOffset.toFloat()
        }

        val range = getMax() - getMin()
        progress += scale * range + getMin()

        setHotspot(x.toFloat(), y.toFloat())
        setProgress(Math.round(progress))
        mAccessibilitySeekListener?.onAccessibilitySeekProgress(mProgress)
    }

    /**
     * Tries to claim the user's drag motion, and requests disallowing any
     * ancestors from stealing events in the drag.
     */
    private fun attemptClaimDrag() {
        //if (mParent != null) {
        //    mParent.requestDisallowInterceptTouchEvent(true);
        //}
    }

    /**
     * This is called when the user has started touching this widget.
     */
    private fun onStartTrackingTouch() {
        mIsDragging = true
    }

    /**
     * This is called when the user either releases his touch or the touch is
     * canceled.
     */
    private fun onStopTrackingTouch() {
        mIsDragging = false
    }

    @Synchronized
    fun getMin(): Int {
        return 0
    }
}
