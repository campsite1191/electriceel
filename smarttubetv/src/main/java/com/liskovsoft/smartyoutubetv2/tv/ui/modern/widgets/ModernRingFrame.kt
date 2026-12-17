package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

/**
 * Circular frame that draws the focus ring outside of its bounds (parent must not clip children).
 */
class ModernRingFrame @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringInset: Float = resources.getDimension(R.dimen.modern_focus_ring_inset)
    private var extraFocusListener: OnFocusChangeListener? = null

    init {
        ringPaint.style = Paint.Style.STROKE
        ringPaint.strokeWidth = resources.getDimension(R.dimen.modern_focus_ring_width)
        ringPaint.color = ModernColorScheme.focusRing(context)
        setWillNotDraw(false)

        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        clipToOutline = true
    }

    fun setExtraFocusListener(listener: OnFocusChangeListener?) {
        extraFocusListener = listener
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        (parent as? View)?.invalidate()
        extraFocusListener?.onFocusChange(this, gainFocus)
    }

    /**
     * Drawn by the parent since the frame itself clips to its circle.
     */
    fun drawRing(canvas: Canvas) {
        if (!isFocused) {
            return
        }

        val half = ringPaint.strokeWidth / 2
        val radius = width / 2f + ringInset - half
        canvas.drawCircle(left + width / 2f, top + height / 2f, radius, ringPaint)
    }
}
