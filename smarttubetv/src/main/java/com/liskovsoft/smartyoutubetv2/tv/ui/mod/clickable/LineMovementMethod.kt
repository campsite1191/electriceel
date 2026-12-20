package com.liskovsoft.smartyoutubetv2.tv.ui.mod.clickable

import android.text.Layout
import android.text.Spannable
import android.text.method.LinkMovementMethod
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

/**
 * Scrolls the text down a line at a time with its top line whole. The stock one lines up the bottom line with the bottom, which
 * cuts the top line in half when the view isn't a whole number of lines high. Scrolling up lines up the top already. The links
 * work as they do in LinkMovementMethod.
 */
class LineMovementMethod : LinkMovementMethod() {
    override fun down(widget: TextView, buffer: Spannable): Boolean {
        val scrollY = widget.scrollY
        val isHandled = super.down(widget, buffer)

        // Nothing further down, or it went to a link
        if (!isHandled || widget.scrollY == scrollY) {
            return isHandled
        }

        // Scrolled the stock way: a line from where it was instead
        widget.scrollTo(widget.scrollX, scrollY)
        scrollLinesDown(widget, 1)

        return true
    }

    /**
     * The first line that isn't whole in view goes to the top
     */
    override fun pageDown(widget: TextView, buffer: Spannable): Boolean {
        val layout = widget.layout ?: return false

        val scrollY = widget.scrollY
        val bottom = scrollY + getInnerHeight(widget)
        var wholeLines = 0

        var line = layout.getLineForVertical(scrollY)
        while (line < layout.lineCount && layout.getLineBottom(line) <= bottom) {
            if (layout.getLineTop(line) >= scrollY) {
                wholeLines++
            }
            line++
        }

        return scrollLinesDown(widget, max(wholeLines, 1))
    }

    companion object {
        private var instance: LineMovementMethod? = null

        @JvmStatic
        fun getInstance(): LineMovementMethod {
            if (instance == null) {
                instance = LineMovementMethod()
            }

            return instance!!
        }

        /**
         * The top line goes down by the lines, lined up with the top. Not past the last line whole in view.
         */
        private fun scrollLinesDown(widget: TextView, lines: Int): Boolean {
            val layout = widget.layout ?: return false

            if (layout.lineCount == 0) {
                return false
            }

            val scrollY = widget.scrollY
            val lastLine = layout.lineCount - 1

            if (layout.getLineBottom(lastLine) <= scrollY + getInnerHeight(widget)) {
                return false
            }

            // A top line cut short (e.g. scrolled to a link) counts as the first one moved past
            val topLine = layout.getLineForVertical(scrollY)
            widget.scrollTo(widget.scrollX, layout.getLineTop(min(topLine + lines, lastLine)))

            return true
        }

        private fun getInnerHeight(widget: TextView): Int {
            return widget.height - widget.totalPaddingTop - widget.totalPaddingBottom
        }
    }
}
