package com.campsite1191.cove.ui.widgets.speedmarquee

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.TypedArray
import android.graphics.Rect
import android.util.AttributeSet
import android.view.ViewTreeObserver
import android.view.animation.LinearInterpolator
import android.widget.Scroller
import android.widget.TextView
import androidx.core.content.withStyledAttributes
import com.campsite1191.cove.R

@SuppressLint("AppCompatCustomView")
class SpeedMarquee : TextView {
    private var typedArray: TypedArray? = null
    private val textScroller: Scroller
    private var xPaused = 0
    private var isPaused = true
    private var scrollSpeed = 2.0f
    private var onGlobalLayoutListener: ViewTreeObserver.OnGlobalLayoutListener? = null

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, android.R.attr.textViewStyle)

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
        setSingleLine()
        ellipsize = null
        visibility = VISIBLE

        if (attrs != null) {
            typedArray = context.obtainStyledAttributes(attrs, R.styleable.SpeedMarquee)
            scrollSpeed = requireNotNull(typedArray).getFloat(R.styleable.SpeedMarquee_marquee_speed, 2.0f)
            requireNotNull(typedArray).recycle()
        }

        onGlobalLayoutListener = ViewTreeObserver.OnGlobalLayoutListener { startScroll() }
        viewTreeObserver.addOnGlobalLayoutListener(onGlobalLayoutListener)
        textScroller = Scroller(context, LinearInterpolator())
    }

    override fun onDetachedFromWindow() {
        removeGlobalListener()
        super.onDetachedFromWindow()
    }

    fun startScroll() {
        val needsScrolling = checkIfNeedsScrolling()
        xPaused = -1 * (width / 2)
        isPaused = true
        if (needsScrolling) {
            resumeScroll()
        } else {
            pauseScroll()
        }
        removeGlobalListener()
    }

    private fun startScrollAfterUpdate(currX: Int) {
        val needsScrolling = checkIfNeedsScrolling()
        xPaused = currX
        isPaused = true
        if (needsScrolling) {
            resumeScroll()
        } else {
            pauseScroll()
        }
        removeGlobalListener()
    }

    @Synchronized
    private fun removeGlobalListener() {
        try {
            val listener = onGlobalLayoutListener
            if (listener != null) {
                viewTreeObserver.removeOnGlobalLayoutListener(listener)
                onGlobalLayoutListener = null
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun checkIfNeedsScrolling(): Boolean {
        measure(0, 0)
        val textViewWidth = width
        if (textViewWidth == 0) return false
        val textWidth = textLength
        return textWidth > textViewWidth
    }

    fun resumeScroll() {
        if (!isPaused) return
        setHorizontallyScrolling(true)
        setScroller(textScroller)
        val scrollingLen = calculateScrollingLen()
        val distance = scrollingLen - (width + xPaused)
        val duration = (10f * distance / scrollSpeed).toInt()
        visibility = VISIBLE
        textScroller.startScroll(xPaused, 0, distance, 0, duration)
        invalidate()
        isPaused = false
    }

    private fun calculateScrollingLen(): Int = textLength + width

    private val textLength: Int
        get() {
            val rect = Rect()
            paint.getTextBounds(text.toString(), 0, text.length, rect)
            return rect.width()
        }

    fun pauseScroll() {
        if (isPaused) return
        isPaused = true
        xPaused = textScroller.currX
        textScroller.abortAnimation()
    }

    override fun computeScroll() {
        super.computeScroll()
        if (textScroller.isFinished && !isPaused) {
            startScroll()
        }
    }

    fun updateSpeed(value: Float) {
        scrollSpeed = value
        startScrollAfterUpdate(textScroller.currX)
    }

    val speedValue: Float get() = scrollSpeed
}
