package com.stfalcon.chatkit.commons.widgets

import android.content.Context
import android.util.AttributeSet
import android.widget.RelativeLayout

/**
 * https://stackoverflow.com/questions/34277425/recyclerview-items-lose-focus
 */
open class FocusFixRelativeLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr, defStyleRes) {

    override fun clearFocus() {
        if (parent != null) {
            super.clearFocus()
        }
    }
}
