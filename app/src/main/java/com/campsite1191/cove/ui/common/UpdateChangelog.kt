package com.campsite1191.cove.ui.common

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextDirectionHeuristics
import android.text.style.LeadingMarginSpan
import android.view.KeyEvent
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.model.errors.UpdateFoundData
import kotlin.math.ceil

/**
 * The changelog of the pinned Update section, the same in every skin (StatePage, ErrorDialogFragment): Install update at the
 * top, the version and its changes under it, left-justified (also on a right-to-left page, along the column's right edge there), the
 * changes scrolled with Up and Down.
 */
object UpdateChangelog {
    /**
     * The changes by version, the newest first: each version's name on a line of its own, its changes under it, an empty line before
     * the next version. A change is a paragraph after a dash: one too long for one line goes on under its own text, not under the dash.
     */
    fun setChanges(view: TextView, changesByVersion: Map<String, List<String>>) {
        val indent = ceil(view.paint.measureText(UpdateFoundData.CHANGE_PREFIX).toDouble()).toInt()
        val text = SpannableStringBuilder()

        for ((version, changes) in changesByVersion) {
            if (text.isNotEmpty()) {
                text.append("\n\n")
            }

            text.append(version)

            for (change in changes) {
                text.append('\n')
                val start = text.length
                text.append(UpdateFoundData.CHANGE_PREFIX).append(change)
                text.setSpan(LeadingMarginSpan.Standard(0, indent), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        // In the changelog's own direction, not the page's, all of it one way (a version's name has none of its own): English stays
        // left-justified on a right-to-left page, its block at the column's start (the layouts' ShrinkWrapTextView, textStart)
        view.setTextDirection(
            if (TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length)) {
                View.TEXT_DIRECTION_RTL
            } else {
                View.TEXT_DIRECTION_LTR
            }
        )
        view.text = text
    }

    /**
     * The changes take the focus only when there's more of them than they show: Down from the button stays on it otherwise.
     * Up from their top goes back to the button, not past it (the classic skin sends Up from anywhere to its title), and the end key
     * stays (the classic skin sends it to the button).
     */
    fun setupScroll(scroll: ScrollView, button: View?) {
        scroll.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            view.isFocusable = view.canScrollVertically(1) || view.canScrollVertically(-1)
        }

        scroll.setOnKeyListener { view, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP && button != null && !view.canScrollVertically(-1)) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    button.requestFocus()
                }
                return@setOnKeyListener true
            }

            val isRtl = view.layoutDirection == View.LAYOUT_DIRECTION_RTL
            keyCode == (if (isRtl) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }
}
