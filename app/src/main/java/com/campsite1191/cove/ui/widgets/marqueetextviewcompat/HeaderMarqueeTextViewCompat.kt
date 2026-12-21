package com.campsite1191.cove.ui.widgets.marqueetextviewcompat

import android.content.Context
import android.util.AttributeSet
import com.campsite1191.cove.util.ViewUtil

/**
 * MarqueeTextView used in browse section headers
 */
class HeaderMarqueeTextViewCompat @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : MarqueeTextViewCompat(context, attrs, defStyleAttr) {
    init {
        ViewUtil.applyMarqueeRtlParams(this, true)
    }
}
