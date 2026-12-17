package com.r0adkll.slidr.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.ViewGroupCompat
import com.r0adkll.slidr.model.SlidrConfig
import com.r0adkll.slidr.model.SlidrInterface
import com.r0adkll.slidr.model.SlidrPosition
import com.r0adkll.slidr.util.ViewDragHelper
import kotlin.math.abs

open class SliderPanel : FrameLayout {

    private var screenWidth = 0
    private var screenHeight = 0

    private lateinit var decorView: View
    private lateinit var dragHelper: ViewDragHelper
    private var listener: OnPanelSlideListener? = null
    private lateinit var scrimPaint: Paint
    private lateinit var scrimRenderer: ScrimRenderer

    private var isLocked = false
    private var isEdgeTouched = false
    private var edgePosition = 0

    private lateinit var config: SlidrConfig

    constructor(context: Context) : super(context)

    constructor(context: Context, decorView: View, config: SlidrConfig?) : super(context) {
        this.decorView = decorView
        this.config = config ?: SlidrConfig.Builder().build()
        init()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (isLocked) {
            return false
        }

        if (config.isEdgeOnly) {
            isEdgeTouched = canDragFromEdge(ev)
        }

        // Fix for pull request #13 and issue #12
        val interceptForDrag = try {
            dragHelper.shouldInterceptTouchEvent(ev)
        } catch (e: Exception) {
            false
        }

        return interceptForDrag && !isLocked
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isLocked) {
            return false
        }

        try {
            dragHelper.processTouchEvent(event)
        } catch (e: IllegalArgumentException) {
            return false
        }

        return true
    }

    override fun computeScroll() {
        super.computeScroll()
        if (dragHelper.continueSettling(true)) {
            ViewCompat.postInvalidateOnAnimation(this)
        }
    }

    override fun onDraw(canvas: Canvas) {
        scrimRenderer.render(canvas, config.position, scrimPaint)
    }

    /**
     * Set the panel slide listener that gets called based on slider changes
     * @param listener callback implementation
     */
    fun setOnPanelSlideListener(listener: OnPanelSlideListener?) {
        this.listener = listener
    }

    /**
     * Get the default [SlidrInterface] from which to control the panel with after attachment
     */
    fun getDefaultInterface(): SlidrInterface = defaultSlidrInterface

    private val defaultSlidrInterface: SlidrInterface = object : SlidrInterface {
        override fun lock() {
            this@SliderPanel.lock()
        }

        override fun unlock() {
            this@SliderPanel.unlock()
        }
    }

    /**
     * The drag helper callback interface for the Left position
     */
    private val leftCallback: ViewDragHelper.Callback = object : ViewDragHelper.Callback() {

        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            val edgeCase = !config.isEdgeOnly || dragHelper.isEdgeTouched(edgePosition, pointerId)
            return child.id == decorView.id && edgeCase
        }

        override fun clampViewPositionHorizontal(child: View, left: Int, dx: Int): Int {
            return clamp(left, 0, screenWidth)
        }

        override fun getViewHorizontalDragRange(child: View): Int = screenWidth

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val left = releasedChild.left
            var settleLeft = 0
            val leftThreshold = (width.toFloat() * config.distanceThreshold).toInt()
            val isVerticalSwiping = abs(yvel) > config.velocityThreshold

            if (xvel > 0) {
                if (abs(xvel) > config.velocityThreshold && !isVerticalSwiping) {
                    settleLeft = screenWidth
                } else if (left > leftThreshold) {
                    settleLeft = screenWidth
                }
            } else if (xvel == 0f) {
                if (left > leftThreshold) {
                    settleLeft = screenWidth
                }
            }

            // MOD: do partial slide (remove this block to revert original)
            if (config.isPartialSlide && settleLeft == screenWidth) {
                settleLeft = left
            }

            dragHelper.settleCapturedViewAt(settleLeft, releasedChild.top)
            invalidate()
        }

        override fun onViewPositionChanged(changedView: View, left: Int, top: Int, dx: Int, dy: Int) {
            val percent = 1f - (left.toFloat() / screenWidth.toFloat())
            listener?.onSlideChange(percent)
            applyScrim(percent)
        }

        override fun onViewDragStateChanged(state: Int) {
            listener?.onStateChanged(state)
            if (state == ViewDragHelper.STATE_IDLE) {
                if (decorView.left == 0) {
                    listener?.onOpened()
                } else {
                    listener?.onClosed()
                }
            }
        }
    }

    /**
     * The drag helper callbacks for dragging the slidr attachment from the right of the screen
     */
    private val rightCallback: ViewDragHelper.Callback = object : ViewDragHelper.Callback() {

        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            val edgeCase = !config.isEdgeOnly || dragHelper.isEdgeTouched(edgePosition, pointerId)
            return child.id == decorView.id && edgeCase
        }

        override fun clampViewPositionHorizontal(child: View, left: Int, dx: Int): Int {
            return clamp(left, -screenWidth, 0)
        }

        override fun getViewHorizontalDragRange(child: View): Int = screenWidth

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val left = releasedChild.left
            var settleLeft = 0
            val leftThreshold = (width.toFloat() * config.distanceThreshold).toInt()
            val isVerticalSwiping = abs(yvel) > config.velocityThreshold

            if (xvel < 0) {
                if (abs(xvel) > config.velocityThreshold && !isVerticalSwiping) {
                    settleLeft = -screenWidth
                } else if (left < -leftThreshold) {
                    settleLeft = -screenWidth
                }
            } else if (xvel == 0f) {
                if (left < -leftThreshold) {
                    settleLeft = -screenWidth
                }
            }

            dragHelper.settleCapturedViewAt(settleLeft, releasedChild.top)
            invalidate()
        }

        override fun onViewPositionChanged(changedView: View, left: Int, top: Int, dx: Int, dy: Int) {
            val percent = 1f - (abs(left).toFloat() / screenWidth.toFloat())
            listener?.onSlideChange(percent)
            applyScrim(percent)
        }

        override fun onViewDragStateChanged(state: Int) {
            listener?.onStateChanged(state)
            if (state == ViewDragHelper.STATE_IDLE) {
                if (decorView.left == 0) {
                    listener?.onOpened()
                } else {
                    listener?.onClosed()
                }
            }
        }
    }

    /**
     * The drag helper callbacks for dragging the slidr attachment from the top of the screen
     */
    private val topCallback: ViewDragHelper.Callback = object : ViewDragHelper.Callback() {

        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            return child.id == decorView.id && (!config.isEdgeOnly || isEdgeTouched)
        }

        override fun clampViewPositionVertical(child: View, top: Int, dy: Int): Int {
            return clamp(top, 0, screenHeight)
        }

        override fun getViewVerticalDragRange(child: View): Int = screenHeight

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val top = releasedChild.top
            var settleTop = 0
            val topThreshold = (height.toFloat() * config.distanceThreshold).toInt()
            val isSideSwiping = abs(xvel) > config.velocityThreshold

            if (yvel > 0) {
                if (abs(yvel) > config.velocityThreshold && !isSideSwiping) {
                    settleTop = screenHeight
                } else if (top > topThreshold) {
                    settleTop = screenHeight
                }
            } else if (yvel == 0f) {
                if (top > topThreshold) {
                    settleTop = screenHeight
                }
            }

            dragHelper.settleCapturedViewAt(releasedChild.left, settleTop)
            invalidate()
        }

        override fun onViewPositionChanged(changedView: View, left: Int, top: Int, dx: Int, dy: Int) {
            val percent = 1f - (abs(top).toFloat() / screenHeight.toFloat())
            listener?.onSlideChange(percent)
            applyScrim(percent)
        }

        override fun onViewDragStateChanged(state: Int) {
            listener?.onStateChanged(state)
            if (state == ViewDragHelper.STATE_IDLE) {
                if (decorView.top == 0) {
                    listener?.onOpened()
                } else {
                    listener?.onClosed()
                }
            }
        }
    }

    /**
     * The drag helper callbacks for dragging the slidr attachment from the bottom of the screen
     */
    private val bottomCallback: ViewDragHelper.Callback = object : ViewDragHelper.Callback() {

        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            return child.id == decorView.id && (!config.isEdgeOnly || isEdgeTouched)
        }

        override fun clampViewPositionVertical(child: View, top: Int, dy: Int): Int {
            return clamp(top, -screenHeight, 0)
        }

        override fun getViewVerticalDragRange(child: View): Int = screenHeight

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val top = releasedChild.top
            var settleTop = 0
            val topThreshold = (height.toFloat() * config.distanceThreshold).toInt()
            val isSideSwiping = abs(xvel) > config.velocityThreshold

            if (yvel < 0) {
                if (abs(yvel) > config.velocityThreshold && !isSideSwiping) {
                    settleTop = -screenHeight
                } else if (top < -topThreshold) {
                    settleTop = -screenHeight
                }
            } else if (yvel == 0f) {
                if (top < -topThreshold) {
                    settleTop = -screenHeight
                }
            }

            dragHelper.settleCapturedViewAt(releasedChild.left, settleTop)
            invalidate()
        }

        override fun onViewPositionChanged(changedView: View, left: Int, top: Int, dx: Int, dy: Int) {
            val percent = 1f - (abs(top).toFloat() / screenHeight.toFloat())
            listener?.onSlideChange(percent)
            applyScrim(percent)
        }

        override fun onViewDragStateChanged(state: Int) {
            listener?.onStateChanged(state)
            if (state == ViewDragHelper.STATE_IDLE) {
                if (decorView.top == 0) {
                    listener?.onOpened()
                } else {
                    listener?.onClosed()
                }
            }
        }
    }

    /**
     * The drag helper callbacks for dragging the slidr attachment in both vertical directions
     */
    private val verticalCallback: ViewDragHelper.Callback = object : ViewDragHelper.Callback() {

        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            return child.id == decorView.id && (!config.isEdgeOnly || isEdgeTouched)
        }

        override fun clampViewPositionVertical(child: View, top: Int, dy: Int): Int {
            return clamp(top, -screenHeight, screenHeight)
        }

        override fun getViewVerticalDragRange(child: View): Int = screenHeight

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val top = releasedChild.top
            var settleTop = 0
            val topThreshold = (height.toFloat() * config.distanceThreshold).toInt()
            val isSideSwiping = abs(xvel) > config.velocityThreshold

            if (yvel > 0) {
                // Being slinged down
                if (abs(yvel) > config.velocityThreshold && !isSideSwiping) {
                    settleTop = screenHeight
                } else if (top > topThreshold) {
                    settleTop = screenHeight
                }
            } else if (yvel < 0) {
                // Being slinged up
                if (abs(yvel) > config.velocityThreshold && !isSideSwiping) {
                    settleTop = -screenHeight
                } else if (top < -topThreshold) {
                    settleTop = -screenHeight
                }
            } else {
                if (top > topThreshold) {
                    settleTop = screenHeight
                } else if (top < -topThreshold) {
                    settleTop = -screenHeight
                }
            }

            dragHelper.settleCapturedViewAt(releasedChild.left, settleTop)
            invalidate()
        }

        override fun onViewPositionChanged(changedView: View, left: Int, top: Int, dx: Int, dy: Int) {
            val percent = 1f - (abs(top).toFloat() / screenHeight.toFloat())
            listener?.onSlideChange(percent)
            applyScrim(percent)
        }

        override fun onViewDragStateChanged(state: Int) {
            listener?.onStateChanged(state)
            if (state == ViewDragHelper.STATE_IDLE) {
                if (decorView.top == 0) {
                    listener?.onOpened()
                } else {
                    listener?.onClosed()
                }
            }
        }
    }

    /**
     * The drag helper callbacks for dragging the slidr attachment in both horizontal directions
     */
    private val horizontalCallback: ViewDragHelper.Callback = object : ViewDragHelper.Callback() {

        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            val edgeCase = !config.isEdgeOnly || dragHelper.isEdgeTouched(edgePosition, pointerId)
            return child.id == decorView.id && edgeCase
        }

        override fun clampViewPositionHorizontal(child: View, left: Int, dx: Int): Int {
            return clamp(left, -screenWidth, screenWidth)
        }

        override fun getViewHorizontalDragRange(child: View): Int = screenWidth

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val left = releasedChild.left
            var settleLeft = 0
            val leftThreshold = (width.toFloat() * config.distanceThreshold).toInt()
            val isVerticalSwiping = abs(yvel) > config.velocityThreshold

            if (xvel > 0) {
                if (abs(xvel) > config.velocityThreshold && !isVerticalSwiping) {
                    settleLeft = screenWidth
                } else if (left > leftThreshold) {
                    settleLeft = screenWidth
                }
            } else if (xvel < 0) {
                if (abs(xvel) > config.velocityThreshold && !isVerticalSwiping) {
                    settleLeft = -screenWidth
                } else if (left < -leftThreshold) {
                    settleLeft = -screenWidth
                }
            } else {
                if (left > leftThreshold) {
                    settleLeft = screenWidth
                } else if (left < -leftThreshold) {
                    settleLeft = -screenWidth
                }
            }

            dragHelper.settleCapturedViewAt(settleLeft, releasedChild.top)
            invalidate()
        }

        override fun onViewPositionChanged(changedView: View, left: Int, top: Int, dx: Int, dy: Int) {
            val percent = 1f - (abs(left).toFloat() / screenWidth.toFloat())
            listener?.onSlideChange(percent)
            applyScrim(percent)
        }

        override fun onViewDragStateChanged(state: Int) {
            listener?.onStateChanged(state)
            if (state == ViewDragHelper.STATE_IDLE) {
                if (decorView.left == 0) {
                    listener?.onOpened()
                } else {
                    listener?.onClosed()
                }
            }
        }
    }

    private fun init() {
        setWillNotDraw(false)
        screenWidth = resources.displayMetrics.widthPixels

        val density = resources.displayMetrics.density
        val minVel = MIN_FLING_VELOCITY.toFloat() * density

        val callback: ViewDragHelper.Callback = when (config.position) {
            SlidrPosition.LEFT -> {
                edgePosition = ViewDragHelper.EDGE_LEFT
                leftCallback
            }
            SlidrPosition.RIGHT -> {
                edgePosition = ViewDragHelper.EDGE_RIGHT
                rightCallback
            }
            SlidrPosition.TOP -> {
                edgePosition = ViewDragHelper.EDGE_TOP
                topCallback
            }
            SlidrPosition.BOTTOM -> {
                edgePosition = ViewDragHelper.EDGE_BOTTOM
                bottomCallback
            }
            SlidrPosition.VERTICAL -> {
                edgePosition = ViewDragHelper.EDGE_TOP or ViewDragHelper.EDGE_BOTTOM
                verticalCallback
            }
            SlidrPosition.HORIZONTAL -> {
                edgePosition = ViewDragHelper.EDGE_LEFT or ViewDragHelper.EDGE_RIGHT
                horizontalCallback
            }
        }

        dragHelper = ViewDragHelper.create(this, config.sensitivity, callback)
        dragHelper.setMinVelocity(minVel)
        dragHelper.setEdgeTrackingEnabled(edgePosition)

        ViewGroupCompat.setMotionEventSplittingEnabled(this, false)

        // Setup the dimmer view
        scrimPaint = Paint()
        scrimPaint.color = config.scrimColor
        scrimPaint.alpha = toAlpha(config.scrimStartAlpha)
        scrimRenderer = ScrimRenderer(this, decorView)

        /*
         * This is so we can get the height of the view and
         * ignore the system navigation that would be included if we
         * retrieved this value from the DisplayMetrics
         */
        post {
            screenHeight = height
        }
    }

    private fun lock() {
        dragHelper.abort()
        isLocked = true
    }

    private fun unlock() {
        dragHelper.abort()
        isLocked = false
    }

    private fun canDragFromEdge(ev: MotionEvent): Boolean {
        val x = ev.x
        val y = ev.y

        return when (config.position) {
            SlidrPosition.LEFT -> x < config.getEdgeSize(width.toFloat())
            SlidrPosition.RIGHT -> x > width.toFloat() - config.getEdgeSize(width.toFloat())
            SlidrPosition.BOTTOM -> y > height.toFloat() - config.getEdgeSize(height.toFloat())
            SlidrPosition.TOP -> y < config.getEdgeSize(height.toFloat())
            SlidrPosition.HORIZONTAL ->
                x < config.getEdgeSize(width.toFloat()) ||
                    x > width.toFloat() - config.getEdgeSize(width.toFloat())
            SlidrPosition.VERTICAL ->
                y < config.getEdgeSize(height.toFloat()) ||
                    y > height.toFloat() - config.getEdgeSize(height.toFloat())
        }
    }

    private fun applyScrim(percent: Float) {
        val alpha = (percent * (config.scrimStartAlpha - config.scrimEndAlpha)) + config.scrimEndAlpha
        scrimPaint.alpha = toAlpha(alpha)
        invalidate(scrimRenderer.getDirtyRect(config.position))
    }

    companion object {
        private const val MIN_FLING_VELOCITY = 400 // dips per second

        private fun clamp(value: Int, min: Int, max: Int): Int {
            return Math.max(min, Math.min(max, value))
        }

        private fun toAlpha(percentage: Float): Int {
            return (percentage * 255f).toInt()
        }
    }

    /**
     * The panel sliding interface that gets called
     * whenever the panel is closed or opened
     */
    interface OnPanelSlideListener {
        fun onStateChanged(state: Int)
        fun onClosed()
        fun onOpened()
        fun onSlideChange(percent: Float)
    }
}
