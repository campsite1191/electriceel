package com.campsite1191.cove.ui.widgets

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout

/**
 * FrameLayout that avoids creating a hardware layer when a transition animates its alpha.
 */
class NonOverlappingFrameLayout(
    context: Context,
    attrs: AttributeSet?
) : FrameLayout(context, attrs) {
    constructor(context: Context) : this(context, null)

    override fun hasOverlappingRendering(): Boolean = false
}
