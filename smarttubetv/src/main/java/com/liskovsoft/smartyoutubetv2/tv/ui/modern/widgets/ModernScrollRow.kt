package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.widget.HorizontalScrollView
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * Row that scrolls with the focus: the focused item stays the screen margin away from the edges.
 */
class ModernScrollRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : HorizontalScrollView(context, attrs) {
    private val edge = resources.getDimensionPixelSize(R.dimen.modern_content_left)

    override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect): Int {
        val withEdges = Rect(rect)
        withEdges.inset(-edge, 0)
        return super.computeScrollDeltaToGetChildRectOnScreen(withEdges)
    }
}
