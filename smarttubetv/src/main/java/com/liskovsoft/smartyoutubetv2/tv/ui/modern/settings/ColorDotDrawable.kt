package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.ViewCompat
import com.liskovsoft.smartyoutubetv2.tv.R
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A color dot of the custom theme editor: its color in a ring, and a check badge when picked.
 */
class ColorDotDrawable(
    context: Context,
    color: Int,
    ring: Int,
    private val ringWidth: Float,
    checkBadge: Int,
    badgeEdge: Int,
    private val badgeSize: Float,
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badge = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgeEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgeEdgeWidth: Float
    private val check: Drawable?

    init {
        val dp = context.resources.displayMetrics.density
        fill.color = color
        ringPaint.style = Paint.Style.STROKE
        ringPaint.color = ring
        ringPaint.strokeWidth = ringWidth
        badge.color = checkBadge
        badgeEdgePaint.color = badgeEdge
        badgeEdgeWidth = 1.5f * dp

        if (checkBadge != 0) {
            val drawable = ContextCompat.getDrawable(context, R.drawable.modern_ic_check)
            check = drawable?.mutate()?.let { DrawableCompat.wrap(it) }
            if (check != null) {
                DrawableCompat.setTint(
                    check,
                    if (ColorUtils.calculateLuminance(checkBadge) > 0.45) 0xFF0F0F0F.toInt() else Color.WHITE,
                )
            }
        } else {
            check = null
        }
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        val radius = min(bounds.width(), bounds.height()) / 2f
        canvas.drawCircle(cx, cy, radius, fill)

        if (ringWidth > 0) {
            canvas.drawCircle(cx, cy, radius - ringWidth / 2f, ringPaint)
        }

        val checkDrawable = check ?: return
        val rtl = DrawableCompat.getLayoutDirection(this) == ViewCompat.LAYOUT_DIRECTION_RTL
        val out = badgeSize / 4f
        val left = if (rtl) bounds.left - out else bounds.right + out - badgeSize
        val top = bounds.top - out
        val half = badgeSize / 2f
        canvas.drawCircle(left + half, top + half, half + badgeEdgeWidth, badgeEdgePaint)
        canvas.drawCircle(left + half, top + half, half, badge)
        val padding = (badgeSize / 6f).roundToInt()
        checkDrawable.setBounds(
            left.roundToInt() + padding,
            top.roundToInt() + padding,
            (left + badgeSize).roundToInt() - padding,
            (top + badgeSize).roundToInt() - padding,
        )
        checkDrawable.draw(canvas)
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        ringPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        ringPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
