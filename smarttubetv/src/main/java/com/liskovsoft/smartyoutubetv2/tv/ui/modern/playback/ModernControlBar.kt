package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.InsetDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Control bar of the modern player.<br></br>
 * Transport bar (previous, play/pause, next) is laid out exactly centered on the row.<br></br>
 * Secondary bar spans the whole row: left group buttons from the start, social and other groups from the end. Each side
 * is one pill, its buttons side by side, so the bar is symmetric around the transport bar. The social group goes to the
 * side that keeps the two pills closest in width (when it fits there). The label of the focused button is drawn below it.
 */
class ModernControlBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet?,
    defStyle: Int = 0
) : ControlBar(context, attrs, defStyle) {
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val buttonsHeight: Int
    private val centerGap: Int
    private val labelTop: Int
    private val transportGap: Int
    private val buttonSize: Int
    private val compactButtonSize: Int
    private val transportWidth: Int
    private val labelsEnabled: Boolean
    /**
     * The social group is laid out after the left group, in the start pill (else before the other group, in the end pill).
     */
    private var socialAtStart = false

    init {
        val res = resources
        buttonsHeight = res.getDimensionPixelSize(R.dimen.modern_player_controls_height)
        centerGap = res.getDimensionPixelSize(R.dimen.modern_player_center_gap)
        labelTop = res.getDimensionPixelSize(R.dimen.modern_player_label_top)
        transportGap = res.getDimensionPixelSize(R.dimen.modern_player_transport_min_gap)
        buttonSize = res.getDimensionPixelSize(R.dimen.modern_player_button)
        compactButtonSize = res.getDimensionPixelSize(R.dimen.modern_player_button_compact)
        // The label under the focused button: always on in this bar (the row reserves its space)
        labelsEnabled = true
        transportWidth = 2 * buttonSize + res.getDimensionPixelSize(R.dimen.modern_player_play_button) + 2 * centerGap

        pillPaint.color = ContextCompat.getColor(context, R.color.modern_white_20)
        pillBorderPaint.color = ContextCompat.getColor(context, R.color.modern_white_20)
        pillBorderPaint.strokeWidth = res.getDimensionPixelSize(R.dimen.modern_player_pill_border).toFloat()
        pillBorderPaint.style = Paint.Style.STROKE
        labelPaint.color = ContextCompat.getColor(context, R.color.modern_text_primary)
        labelPaint.textSize = res.getDimension(R.dimen.modern_player_pill_text)
        labelPaint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        labelPaint.textAlign = Paint.Align.CENTER

        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
    }

    /**
     * Up from the buttons goes to the progress bar (the generic search would reach the hidden top edge and close the overlay).
     */
    override fun focusSearch(focused: View, direction: Int): View {
        if (direction == View.FOCUS_UP) {
            var current: View = this
            while (current.parent is View && current.id != R.id.transport_row) {
                current = current.parent as View
            }
            val progress = current.findViewById<View>(R.id.playback_progress)
            if (progress != null && progress.isFocusable && progress.visibility == View.VISIBLE) {
                return progress
            }
        }

        return super.focusSearch(focused, direction)
    }

    private fun isTransportBar(): Boolean {
        return parent is View && (parent as View).id == R.id.controls_dock
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (!isTransportBar()) {
            fitGroups(MeasureSpec.getSize(widthMeasureSpec))
        }

        var width = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            measureChild(child, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(buttonsHeight, MeasureSpec.AT_MOST))
            width += child.measuredWidth + if (i > 0) centerGap else 0
        }

        if (!isTransportBar()) {
            width = MeasureSpec.getSize(widthMeasureSpec)
        }

        setMeasuredDimension(width, buttonsHeight)
    }

    /**
     * Many enabled buttons: the buttons of both pills get closer (all the same size).
     * The transport bar stays exactly centered whenever one of these arrangements fits, the pills never overlap it.
     */
    private fun fitGroups(width: Int) {
        for (compact in booleanArrayOf(false, true)) {
            applyCompact(compact)

            if (fitsCentered(width)) {
                return
            }
        }

        // No room for a centered transport bar: it moves to the middle of the free space (placeTransport)
        socialAtStart = false
    }

    /**
     * @return true if the pills fit on both sides of the centered transport bar (sets where the social group goes: the
     * side that keeps the two pills closest in width, the end one when even)
     */
    private fun fitsCentered(width: Int): Boolean {
        var start = 0
        var social = 0
        var other = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) {
                continue
            }
            measureChild(child, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(buttonsHeight, MeasureSpec.AT_MOST))
            val group = groupOf(child)
            if (group == ModernActionStyle.GROUP_LEFT) {
                start += child.measuredWidth
            } else if (group == ModernActionStyle.GROUP_SOCIAL) {
                social += child.measuredWidth
            } else {
                other += child.measuredWidth
            }
        }

        // Room on each side of the centered transport bar
        val side = (width - transportWidth) / 2 - transportGap

        val fitsAtEnd = start <= side && social + other <= side
        val fitsAtStart = social > 0 && start + social <= side && other <= side

        if (fitsAtEnd && fitsAtStart) {
            socialAtStart = abs(start + social - other) < abs(start - social - other)
            return true
        }

        if (fitsAtEnd || fitsAtStart) {
            socialAtStart = fitsAtStart
            return true
        }

        return false
    }

    private fun applyCompact(compact: Boolean) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val button = child.findViewById<View>(R.id.button) ?: continue

            val params = button.layoutParams
            val targetWidth = if (compact) compactButtonSize else buttonSize

            if (params.width != targetWidth) {
                params.width = targetWidth
                button.layoutParams = params
                // The focus circle as wide as the button, centered in the pill's height (an oval otherwise)
                val inset = max(0, (params.height - targetWidth) / 2)
                val background = ContextCompat.getDrawable(context, R.drawable.modern_player_button_bg_grouped)
                button.background = if (inset > 0 && background != null) InsetDrawable(background, 0, inset, 0, inset) else background
            }
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (isTransportBar()) {
            layoutTransport()
        } else {
            layoutGroups(r - l)
        }
    }

    private fun layoutTransport() {
        val ordered = ArrayList<View>()

        for (i in 0 until childCount) {
            ordered.add(getChildAt(i))
        }

        // previous | play | next
        ordered.sortWith { a, b -> transportOrder(a) - transportOrder(b) }

        var x = 0

        for (child in ordered) {
            layoutChild(child, x)
            x += child.measuredWidth + centerGap
        }
    }

    private fun layoutGroups(width: Int) {
        var left = 0
        val start = ArrayList<View>()
        val social = ArrayList<View>()
        val other = ArrayList<View>()

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val group = groupOf(child)

            if (group == ModernActionStyle.GROUP_LEFT) {
                start.add(child)
            } else if (group == ModernActionStyle.GROUP_SOCIAL) {
                social.add(child)
            } else {
                other.add(child)
            }
        }

        // Each group's buttons are in their order already: the row's (see ModernVideoPlayerGlue)
        // The start pill: the left group, then the social group when it is on this side, side by side
        val startPill = ArrayList(start)
        val endPill = ArrayList(other)

        if (socialAtStart) {
            startPill.addAll(social)
        } else {
            endPill.addAll(0, social)
        }

        for (child in startPill) {
            if (child.visibility == View.GONE) {
                continue
            }
            layoutChild(child, left)
            left += child.measuredWidth
        }

        // The end pill: the social group when it is on this side, then the other group, side by side up to the end
        var right = width

        for (i in endPill.size - 1 downTo 0) {
            val child = endPill[i]
            if (child.visibility == View.GONE) {
                continue
            }
            right -= child.measuredWidth
            layoutChild(child, right)
        }

        placeTransport(left, right)
    }

    /**
     * The transport bar (separate dock, centered on the row) is moved to the middle of the free space between the
     * start group and the end groups when centered on the row it would come closer than the min gap to one of them.
     */
    private fun placeTransport(freeStart: Int, freeEnd: Int) {
        val parent = parent as? View
        val row = parent?.parent as? View
        val dock = row?.findViewById<View>(R.id.controls_dock) ?: return

        if (parent.left != 0) {
            return
        }

        val dockWidth = dock.measuredWidth
        val centered = (row.width - dockWidth) / 2
        val min = freeStart + transportGap
        val max = freeEnd - transportGap - dockWidth
        val x: Int

        if (centered in min..max) {
            x = centered
        } else {
            // Centered on the row it would touch a group: centered in the free space, same distance from both groups
            x = freeStart + (freeEnd - freeStart - dockWidth) / 2
        }

        dock.translationX = (x - centered).toFloat()
    }

    private fun layoutChild(child: View, x: Int) {
        val top = (buttonsHeight - child.measuredHeight) / 2
        child.layout(x, top, x + child.measuredWidth, top + child.measuredHeight)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (!isTransportBar()) {
            drawPill(canvas, true)
            drawPill(canvas, false)
        }

        super.dispatchDraw(canvas)

        drawFocusedLabel(canvas)
    }

    private fun isOnStartSide(child: View): Boolean {
        val group = groupOf(child)
        return group == ModernActionStyle.GROUP_LEFT || (group == ModernActionStyle.GROUP_SOCIAL && socialAtStart)
    }

    private fun drawPill(canvas: Canvas, startSide: Boolean) {
        var start = Int.MAX_VALUE
        var end = Int.MIN_VALUE
        var top = 0
        var bottom = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (isOnStartSide(child) == startSide && child.visibility == View.VISIBLE) {
                start = min(start, child.left)
                end = max(end, child.right)
                top = child.top
                bottom = child.bottom
            }
        }

        if (start < end) {
            val radius = (bottom - top) / 2f
            rect.set(start.toFloat(), top.toFloat(), end.toFloat(), bottom.toFloat())
            canvas.drawRoundRect(rect, radius, radius, pillPaint)
            canvas.drawRoundRect(rect, radius, radius, pillBorderPaint)
        }
    }

    private fun drawFocusedLabel(canvas: Canvas) {
        if (!labelsEnabled) {
            return
        }

        val focused = focusedChild ?: return

        if (!focused.hasFocus()) {
            return
        }

        val label = focused.getTag(R.id.modern_action_label) as? CharSequence ?: return

        val text = label.toString()
        val halfText = labelPaint.measureText(text) / 2f
        val x = max(halfText, min((focused.left + focused.right) / 2f, width - halfText))
        val y = focused.bottom + labelTop - labelPaint.ascent()
        canvas.drawText(text, x, y, labelPaint)
    }

    private companion object {
        private fun transportOrder(child: View): Int {
            val order = child.getTag(R.id.modern_transport_order)
            return if (order is Int) order else Int.MAX_VALUE
        }

        private fun groupOf(child: View): Int {
            val group = child.getTag(R.id.modern_action_group)
            return if (group is Int) group else ModernActionStyle.GROUP_OTHER
        }
    }
}
