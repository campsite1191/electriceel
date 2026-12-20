package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextviewcompat

import android.content.Context
import android.util.AttributeSet
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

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
