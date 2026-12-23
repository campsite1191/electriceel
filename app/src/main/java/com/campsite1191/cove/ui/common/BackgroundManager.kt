package com.campsite1191.cove.ui.common

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.Window
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow
import androidx.core.graphics.drawable.toDrawable
import androidx.interpolator.view.animation.FastOutLinearInInterpolator
import kotlin.math.max
import kotlin.math.min

/**
 * App-owned replacement for Leanback's BackgroundManager.
 *
 * A full-window [BackgroundView] sits behind the activity's content and cross-fades between
 * background drawables: the outgoing one stays drawn while the incoming one fades in over it.
 * Colors go through the same path as images (a [ColorDrawable]), so color and bitmap changes
 * share one transition.
 */
class BackgroundManager(private val activity: Activity) {
    private var backgroundView: BackgroundView? = null
    private var backgroundDrawable: Drawable? = null
    private var backgroundColor = Color.TRANSPARENT
    private var autoReleaseOnStop = true
    private var lastSetTime = 0L
    private var changeRunnable: ChangeBackgroundRunnable? = null
    private var changeRunnablePending = false
    private val handler = Handler(Looper.getMainLooper())
    private val emptyDrawable = Color.TRANSPARENT.toDrawable()

    private val animator = ValueAnimator.ofInt(0, FULL_ALPHA).apply {
        duration = FADE_DURATION_MS
        interpolator = FastOutLinearInInterpolator()
        addUpdateListener { animation ->
            backgroundView?.setInAlpha(animation.animatedValue as Int)
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                backgroundView?.clearOut()
                handler.post { postChangeRunnable() }
            }
        })
    }

    /**
     * Puts the background behind the content of the given window.
     */
    fun attach(window: Window) {
        if (backgroundView != null) {
            return
        }

        val decorView = window.decorView as FrameLayout
        val view = BackgroundView(activity)
        decorView.addView(
            view,
            0,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        backgroundView = view

        // Like Leanback: the current (or default) background shows at once, without a transition
        updateImmediate()
    }

    fun setColor(color: Int) {
        backgroundColor = color
        backgroundDrawable = null

        if (backgroundView == null) {
            return
        }

        setDrawableInternal(defaultDrawable())
    }

    fun setDrawable(drawable: Drawable?) {
        backgroundDrawable = drawable

        if (backgroundView == null) {
            return
        }

        setDrawableInternal(drawable ?: defaultDrawable())
    }

    fun clearDrawable() {
        setDrawable(null)
    }

    /**
     * Shows the bitmap scaled and cropped to the window, as Leanback did.
     */
    fun setBitmap(bitmap: Bitmap?) {
        if (bitmap == null) {
            setDrawable(null)
            return
        }

        if (bitmap.width <= 0 || bitmap.height <= 0) {
            return
        }

        val metrics = activity.resources.displayMetrics
        val widthPx = metrics.widthPixels
        val heightPx = metrics.heightPixels
        var matrix: Matrix? = null

        if (bitmap.width != widthPx || bitmap.height != heightPx) {
            val bitmapWidth = bitmap.width
            val bitmapHeight = bitmap.height
            val scale = if (bitmapWidth * heightPx > widthPx * bitmapHeight) {
                heightPx.toFloat() / bitmapHeight
            } else {
                widthPx.toFloat() / bitmapWidth
            }
            val subX = min((widthPx / scale).toInt(), bitmapWidth)
            val dx = max(0, (bitmapWidth - subX) / 2)

            matrix = Matrix().apply {
                setScale(scale, scale)
                preTranslate(-dx.toFloat(), 0f)
            }
        }

        setDrawable(MatrixBitmapDrawable(bitmap, matrix))
    }

    /**
     * Drops the drawables held, so their bitmaps can be collected while the activity is stopped.
     */
    fun release() {
        changeRunnable?.let { handler.removeCallbacks(it) }
        changeRunnable = null
        changeRunnablePending = false

        if (animator.isStarted) {
            animator.cancel()
        }

        backgroundView?.clear()
        backgroundDrawable = null
    }

    fun setAutoReleaseOnStop(autoRelease: Boolean) {
        autoReleaseOnStop = autoRelease
    }

    fun isAutoReleaseOnStop(): Boolean = autoReleaseOnStop

    fun getColor(): Int = backgroundColor

    fun getDrawable(): Drawable? = backgroundDrawable

    private fun updateImmediate() {
        val view = backgroundView ?: return
        view.showImmediately(backgroundDrawable ?: defaultDrawable())
    }

    private fun defaultDrawable(): Drawable {
        if (backgroundColor != Color.TRANSPARENT) {
            return backgroundColor.toDrawable()
        }

        val typedArray = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        val resourceId = typedArray.getResourceId(0, -1)
        typedArray.recycle()

        if (resourceId == -1) {
            return emptyDrawable
        }

        return ContextCompat.getDrawable(activity, resourceId) ?: emptyDrawable
    }

    private fun setDrawableInternal(drawable: Drawable) {
        val pending = changeRunnable
        if (pending != null) {
            if (sameDrawable(drawable, pending.drawable)) {
                return
            }

            handler.removeCallbacks(pending)
            changeRunnable = null
        }

        changeRunnable = ChangeBackgroundRunnable(drawable)
        changeRunnablePending = true
        postChangeRunnable()
    }

    private fun postChangeRunnable() {
        val runnable = changeRunnable ?: return
        if (!changeRunnablePending || animator.isStarted) {
            return
        }

        val delay = max(0L, lastSetTime + CHANGE_BG_DELAY_MS - System.currentTimeMillis())
        lastSetTime = System.currentTimeMillis()
        handler.postDelayed(runnable, delay)
        changeRunnablePending = false
    }

    private fun sameDrawable(first: Drawable?, second: Drawable?): Boolean {
        if (first == null || second == null) {
            return false
        }
        if (first === second) {
            return true
        }
        if (first is MatrixBitmapDrawable && second is MatrixBitmapDrawable) {
            if (first.getBitmap().sameAs(second.getBitmap())) {
                return true
            }
        }
        if (first is ColorDrawable && second is ColorDrawable) {
            if (first.color == second.color) {
                return true
            }
        }
        return false
    }

    private inner class ChangeBackgroundRunnable(val drawable: Drawable) : Runnable {
        override fun run() {
            runTask()
            changeRunnable = null
        }

        private fun runTask() {
            val view = backgroundView ?: return
            val current = view.getInDrawable()

            if (current != null) {
                if (sameDrawable(drawable, current)) {
                    return
                }

                // The previous image stays under the new one until the fade ends
                view.moveInToOut()
            }

            applyBackgroundChanges()
        }

        private fun applyBackgroundChanges() {
            val view = backgroundView ?: return

            if (view.getInDrawable() == null) {
                view.setIn(drawable)
                view.setInAlpha(0)
            }

            animator.start()
        }
    }

    private class BackgroundView(context: Context) : View(context) {
        private var outDrawable: Drawable? = null
        private var inDrawable: Drawable? = null
        private var inAlpha = FULL_ALPHA

        init {
            isFocusable = false
            isClickable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun getInDrawable(): Drawable? = inDrawable

        fun setIn(drawable: Drawable) {
            inDrawable = drawable
        }

        fun setInAlpha(alpha: Int) {
            inAlpha = alpha
            invalidate()
        }

        fun moveInToOut() {
            outDrawable = inDrawable
            inDrawable = null
            invalidate()
        }

        fun clearOut() {
            outDrawable = null
            invalidate()
        }

        fun showImmediately(drawable: Drawable) {
            outDrawable = null
            inDrawable = drawable
            inAlpha = FULL_ALPHA
            invalidate()
        }

        fun clear() {
            outDrawable = null
            inDrawable = null
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            outDrawable?.let { draw(it, canvas, FULL_ALPHA) }
            inDrawable?.let { draw(it, canvas, inAlpha) }
        }

        private fun draw(drawable: Drawable, canvas: Canvas, alpha: Int) {
            drawable.setBounds(0, 0, width, height)
            val savedAlpha = drawable.alpha
            drawable.alpha = alpha
            drawable.draw(canvas)
            drawable.alpha = savedAlpha
        }
    }

    /**
     * A [Drawable] over a bitmap, drawn with the matrix that scales and crops it to the window.
     */
    private class MatrixBitmapDrawable(
        private val bitmap: Bitmap,
        private val matrix: Matrix?
    ) : Drawable() {
        private val paint = Paint().apply { isFilterBitmap = true }

        fun getBitmap(): Bitmap = bitmap

        override fun draw(canvas: Canvas) {
            if (matrix == null) {
                canvas.drawBitmap(bitmap, 0f, 0f, paint)
            } else {
                canvas.drawBitmap(bitmap, matrix, paint)
            }
        }

        override fun setAlpha(alpha: Int) {
            if (paint.alpha != alpha) {
                paint.alpha = alpha
                invalidateSelf()
            }
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Drawable")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        override fun getIntrinsicWidth(): Int = bitmap.width

        override fun getIntrinsicHeight(): Int = bitmap.height
    }

    private companion object {
        private const val FULL_ALPHA = 255
        private const val CHANGE_BG_DELAY_MS = 500L
        private const val FADE_DURATION_MS = 500L
    }
}
