package com.campsite1191.cove.ui.widgets.shrinkwrap

import android.annotation.SuppressLint
import android.content.Context
import android.text.Layout
import android.util.AttributeSet
import android.widget.TextView
import kotlin.math.ceil
import kotlin.math.max

/**
 * A wrap_content text as wide as its widest line. A plain TextView takes all of its width as soon as a line wraps, so the space a
 * wrapped line leaves stays in it: in a right-to-left page its left-justified lines didn't reach the column's edge (the changelog of
 * the Update section, see UpdateChangelog).
 */
@SuppressLint("AppCompatCustomView")
class ShrinkWrapTextView(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int
) : TextView(context, attrs, defStyleAttr) {
    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context) : this(context, null, 0)
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        val layout: Layout = this.layout ?: return

        // One line is already as wide as it is, and an exact width is the parent's
        if (layout.lineCount < 2 || MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) {
            return
        }

        var widest = 0f

        for (i in 0 until layout.lineCount) {
            // With its leading margin (a wrapped change's indent), without the space it wrapped at
            widest = max(widest, layout.getLineMax(i))
        }

        val width = ceil(widest).toInt() + compoundPaddingLeft + compoundPaddingRight

        // Measured again at that width, so the text is laid out in the width it's shown in: every line fits it
        if (width < measuredWidth) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec)
        }
    }
}
