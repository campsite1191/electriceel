package com.campsite1191.cove.ui.widgets.marqueetextviewcompat

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.TextUtils.TruncateAt
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.RequiresApi
import com.campsite1191.cove.R
import com.campsite1191.cove.util.ViewUtil

@SuppressLint("AppCompatCustomView")
open class MarqueeTextViewCompat : TextView {
    /**
     * Of the previous step (Choreographer's frame time), 0 for none since the scrolling started
     */
    private var lastFrameTimeNanos = 0L

    private var textFullyVisible = true

    /*
     * Create an internal TextView to ensure the actual text occupies the same space
     * as displayed in TextView. Calculating text length using paint may not match
     * the actual width when rendered in TextView, which can cause the text to be
     * truncated by a few pixels and stop scrolling.
     */
    private var scrollingText: TextView? = null

    // Null while the TextView constructor runs: it calls setEllipsize, which reaches stopScroll, before this is set
    private var frameCallback: Choreographer.FrameCallback? = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            // By the time since the previous step (mSpeed is a step of 1/60 s), not by the refresh rate read at layout: Auto Frame Rate
            // runs the display at the video's rate (e.g. 30 Hz), and a card laid out then scrolled twice as fast back at 60 Hz
            val frames = getFrames(lastFrameTimeNanos, frameTimeNanos)
            lastFrameTimeNanos = frameTimeNanos

            if (scrollRtl) {
                leftX += frames * speed
            } else {
                leftX -= frames * speed
            }

            // invalidate();
            postInvalidateOnAnimation()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private var leftX = 0f

    /**
     * The text scrolls in its own direction, not the view's (see updateScrollDirection)
     */
    private var scrollRtl = false

    /**
     * The offset of the first scrolling frame, which puts its first letter where the still text has it (see updateScrollDirection)
     */
    private var startShift = 0f

    /**
     * Minimum spacing distance between head and tail when scrolling text
     */
    private var space = DEFAULT_SPACE

    /**
     * Text scrolling speed
     */
    private var speed = ORIGINAL_SPEED * 2

    // Focus handling vars
    private var attached = false
    private var laidOut = false
    private var isMarqueeEnabled = false

    constructor(context: Context) : super(context) {
        init(null)
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init(attrs)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        init(attrs)
    }

    private fun init(attrs: AttributeSet?) {
        if (Build.VERSION.SDK_INT <= 19) {
            // super.setHorizontallyScrolling(true); // Android 4: Broken grid layout fix
            super.setEllipsize(TruncateAt.END)
            return
        }

        if (attrs != null) {
            val typedArray: TypedArray = context.obtainStyledAttributes(attrs, R.styleable.MarqueeTextViewCompat)
            space = typedArray.getDimensionPixelSize(
                R.styleable.MarqueeTextViewCompat_space,
                DEFAULT_SPACE
            )
            val speedDp = typedArray.getFloat(
                R.styleable.MarqueeTextViewCompat_speed, DEFAULT_SPEED
            )
            speed = dpToPx(speedDp, context)
            typedArray.recycle()
        } else {
            speed = dpToPx(DEFAULT_SPEED, context)
        }

        val textView = TextView(context, attrs)
        textView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        textView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        textView.maxLines = 1
        textView.maxWidth = Int.MAX_VALUE
        textView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        textView.ellipsize = TruncateAt.END
        scrollingText = textView

        super.setEllipsize(TruncateAt.END) // Important: disable marquee on the container view

        ViewUtil.fixApi28BrokenGridNavigation(this)
    }

    override fun setText(text: CharSequence?, type: BufferType?) {
        super.setText(text, type)
        // When executing the parent constructor, if AttributeSet contains text,
        // setText will be called first, and mTextView is not initialized yet
        scrollingText?.let {
            it.setText(text)
            if (!isLayoutRequested) {
                requestLayout()
            }
        }
    }

    override fun setTextSize(unit: Int, size: Float) {
        super.setTextSize(unit, size)
        // When executing the parent constructor, if AttributeSet contains textSize,
        // setTextSize will be called first, and mTextView is not initialized yet
        scrollingText?.let {
            // In the unit given (setTextSize(float) would read a pixel size as sp: the scrolling text far bigger)
            it.setTextSize(unit, size)
            if (!isLayoutRequested) {
                requestLayout()
            }
        }
    }

    /**
     * The scrolling text in the same font (e.g. not bold when the title isn't)
     */
    override fun setTypeface(tf: Typeface?) {
        super.setTypeface(tf)
        // The parent constructor sets it before mTextView exists
        scrollingText?.let {
            it.typeface = tf
            if (!isLayoutRequested) {
                requestLayout()
            }
        }
    }

    override fun setTypeface(tf: Typeface?, style: Int) {
        super.setTypeface(tf, style)
        scrollingText?.let {
            it.setTypeface(tf, style)
            if (!isLayoutRequested) {
                requestLayout()
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        scrollingText?.let {
            // The scrolling text in the directions of the still one: it has no parent to inherit them from
            // (e.g. a title without letters takes the direction of the app language in both)
            if (it.layoutDirection != layoutDirection) {
                it.layoutDirection = layoutDirection
            }
            if (it.textDirection != textDirection) {
                it.textDirection = textDirection
            }
            it.measure(MeasureSpec.UNSPECIFIED, heightMeasureSpec)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        scrollingText?.let {
            it.layout(left, top, left + it.measuredWidth, bottom)

            laidOut = true

            updateTextFullyVisible()
            updateScrollDirection()
            updateMarquee()
        }
    }

    /**
     * The text scrolls in its own direction, whatever the direction of the view (of the app language): toward the right for
     * an Arabic title in English, toward the left for an English one in Arabic.<br></br>
     * Where the two differ, the still text is aligned at the start of the view and its first letter is at the other end of its
     * line, short of the edge: the scrolling starts from that letter. Where they're the same, it starts from the view's edge.
     */
    private fun updateScrollDirection() {
        val viewRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val textView = scrollingText ?: return
        val textLayout = textView.layout
        val scrollRtl = if (textLayout != null) textLayout.getParagraphDirection(0) == Layout.DIR_RIGHT_TO_LEFT else viewRtl

        if (scrollRtl != this.scrollRtl) {
            // A step already taken the other way (e.g. a reused card, its new title in the other direction)
            leftX = 0f
        }

        this.scrollRtl = scrollRtl
        startShift = 0f

        val layout = layout

        if (layout == null || textLayout == null || scrollRtl == viewRtl) {
            return
        }

        // The first letter where the still text has it, not where the scrolling one would have it from the view's edge
        val stillX = compoundPaddingLeft + layout.getPrimaryHorizontal(0)
        val scrollX = textView.compoundPaddingLeft + textLayout.getPrimaryHorizontal(0) -
            (if (scrollRtl) textView.measuredWidth - width else 0)
        startShift = stillX - scrollX
    }

    override fun onDraw(canvas: Canvas) {
        if (isStaticMode()) {
            // When text width is smaller than view width, do not scroll
            super.onDraw(canvas)
        } else if (scrollRtl) {
            onDrawRTL(canvas)
        } else {
            onDrawLTR(canvas)
        }
    }

    private fun onDrawLTR(canvas: Canvas) {
        val textView = scrollingText ?: return

        // When left shift exceeds actual text length + space, reset mLeftX to create loop scrolling.
        // Modulo, not a single step: frames that weren't drawn may have left it many loops behind,
        // and the text stays off-screen (an empty title) until it catches up.
        val loopWidth = textView.measuredWidth + space
        if (loopWidth > 0 && leftX < -loopWidth) {
            leftX %= loopWidth.toFloat()
        }

        val textLeft = leftX + startShift

        val save = canvas.save()
        canvas.translate(textLeft, 0f)
        textView.draw(canvas)
        canvas.restoreToCount(save)

        // When text is fully displayed, draw second copy on the right side of visible area
        // to create continuous scrolling effect
        if (textLeft + (textView.measuredWidth - width) < 0) {
            val save2 = canvas.save()
            canvas.translate(textLeft + textView.measuredWidth + space, 0f)
            textView.draw(canvas)
            canvas.restoreToCount(save2)
        }
    }

    private fun onDrawRTL(canvas: Canvas) {
        val textView = scrollingText ?: return

        // When right shift exceeds actual text length + space, reset mLeftX to create loop scrolling (modulo, see onDrawLTR)
        val loopWidth = textView.measuredWidth + space
        if (loopWidth > 0 && leftX > loopWidth) {
            leftX %= loopWidth.toFloat()
        }

        val textLeft = -(textView.measuredWidth - width) + leftX + startShift

        val save = canvas.save()
        canvas.translate(textLeft, 0f)
        textView.draw(canvas)
        canvas.restoreToCount(save)

        // When text is fully displayed, draw second copy on the left side of visible area
        // to create continuous scrolling effect
        if (textLeft > 0) {
            val save2 = canvas.save()
            canvas.translate(textLeft - textView.measuredWidth - space, 0f)
            textView.draw(canvas)
            canvas.restoreToCount(save2)
        }
    }

    private fun updateTextFullyVisible() {
        textFullyVisible = true

        // Android 4: Broken grid layout fix
        if (Build.VERSION.SDK_INT <= 19) return

        val layout = layout ?: return

        val lines = layout.lineCount
        for (i in 0 until lines) {
            if (layout.getEllipsisCount(i) > 0) {
                textFullyVisible = false
                break
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()

        attached = false
        stopScroll()
    }

    override fun setBackgroundColor(color: Int) {
        super.setBackgroundColor(color)
        scrollingText?.setBackgroundColor(color)
    }

    override fun setTextColor(color: Int) {
        super.setTextColor(color)
        scrollingText?.setTextColor(color)
    }

    override fun setLayoutDirection(layoutDirection: Int) {
        super.setLayoutDirection(layoutDirection)
        scrollingText?.layoutDirection = layoutDirection
    }

    override fun setTextDirection(textDirection: Int) {
        super.setTextDirection(textDirection)
        scrollingText?.textDirection = textDirection
    }

    override fun setTextAlignment(textAlignment: Int) {
        super.setTextAlignment(textAlignment)
        scrollingText?.textAlignment = textAlignment
    }

    override fun setGravity(gravity: Int) {
        super.setGravity(gravity)
        scrollingText?.gravity = gravity
    }

    @RequiresApi(28)
    override fun setFallbackLineSpacing(enabled: Boolean) {
        super.setFallbackLineSpacing(enabled)
        scrollingText?.isFallbackLineSpacing = enabled
    }

    override fun setIncludeFontPadding(includepad: Boolean) {
        super.setIncludeFontPadding(includepad)
        scrollingText?.setIncludeFontPadding(includepad)
    }

    override fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        super.setPadding(left, top, right, bottom)
        scrollingText?.setPadding(left, top, right, bottom)
    }

    override fun setEllipsize(where: TruncateAt?) {
        if (Build.VERSION.SDK_INT <= 19) {
            return
        }

        isMarqueeEnabled = where == TruncateAt.MARQUEE

        updateMarquee()
    }

    override fun setMarqueeRepeatLimit(marqueeLimit: Int) {
        // NOP
    }

    override fun setHorizontallyScrolling(whether: Boolean) {
        // Android 4: Broken grid layout fix
        if (Build.VERSION.SDK_INT <= 19) {
            super.setHorizontallyScrolling(whether)
        }
        // NOP
    }

    fun setMarqueeSpeedFactor(factor: Float) {
        speed = dpToPx(ORIGINAL_SPEED * factor, context)
    }

    private fun stopScroll() {
        frameCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }

        // Started again, its first step is a frame, not the time it was stopped
        lastFrameTimeNanos = 0
    }

    private fun startScroll() {
        frameCallback?.let { Choreographer.getInstance().postFrameCallback(it) }
    }

    private fun restartScroll() {
        stopScroll()
        startScroll()
    }

    // Convert px value to sp value
    private fun dpToPx(dp: Float, context: Context): Float {
        val density = context.resources.displayMetrics.density
        return dp * density
    }

    private fun isStaticMode(): Boolean {
        return !isMarqueeEnabled ||
            isTextFullyVisible() ||
            !(isFocused || isSelected) ||
            (!attached || !laidOut || !isShown) ||
            // E.g. the player is open: nothing draws the text, so it shouldn't keep scrolling
            windowVisibility != VISIBLE
    }

    private fun isTextFullyVisible(): Boolean {
        return textFullyVisible
    }

    protected open fun updateMarquee() {
        applyMarquee()
    }

    private fun applyMarquee() {
        if (isStaticMode()) {
            leftX = 0f
            stopScroll()
        } else {
            restartScroll()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        // Stops the scrolling while the screen is hidden, restarts it from the start when the screen comes back
        updateMarquee()
    }

    override fun setSelected(selected: Boolean) {
        val old = isSelected
        super.setSelected(selected)
        if (old != selected) {
            updateMarquee()
        }
    }

    companion object {
        /**
         * Unit: PX
         */
        private const val DEFAULT_SPACE = 100

        /**
         * Unit: DP
         */
        private const val ORIGINAL_SPEED = 0.5f // Don't change. The original marquee speed.
        private const val DEFAULT_SPEED = ORIGINAL_SPEED * 2
        private const val BASE_FPS = 60f

        /**
         * The most a step moves, in frames of BASE_FPS: after a stall the text doesn't jump
         */
        private const val MAX_FRAMES_PER_STEP = 4f

        /**
         * How many frames of BASE_FPS a step moves: the time since the previous one, a frame for the first, at most MAX_FRAMES_PER_STEP
         *
         * @param lastFrameTimeNanos of the previous step, 0 for none
         */
        @JvmStatic
        fun getFrames(lastFrameTimeNanos: Long, frameTimeNanos: Long): Float {
            if (lastFrameTimeNanos == 0L) {
                return 1f
            }

            val frames = (frameTimeNanos - lastFrameTimeNanos) * BASE_FPS / 1_000_000_000f

            return frames.coerceIn(0f, MAX_FRAMES_PER_STEP)
        }
    }
}
