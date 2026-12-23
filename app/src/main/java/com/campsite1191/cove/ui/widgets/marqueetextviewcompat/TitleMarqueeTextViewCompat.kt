package com.campsite1191.cove.ui.widgets.marqueetextviewcompat

import android.content.Context
import android.util.AttributeSet
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers

/**
 * MarqueeTextView used in browse pip title, dialog headers and more
 */
class TitleMarqueeTextViewCompat @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : MarqueeTextViewCompat(context, attrs, defStyleAttr) {
    private val updateMarqueeRunnable = Runnable { super.updateMarquee() }

    init {
        init()
    }

    /**
     * Make marquee work even when the view isn't focused (e.g. browse pip title)
     */
    override fun isFocused(): Boolean {
        return true
    }

    override fun updateMarquee() {
        Utils.postDelayed(updateMarqueeRunnable, 1_000)
    }

    private fun init() {
        val currentMaxWidth = maxWidth

        if (currentMaxWidth != -1) {
            val uiScale = MainUIDataEntryPoint.from(context).getUIScale()

            if (!Helpers.floatEquals(uiScale, 1.0f)) {
                maxWidth = (currentMaxWidth / uiScale / uiScale).toInt()
            }
        }
    }
}
