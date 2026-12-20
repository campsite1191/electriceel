package com.campsite1191.cove.ui.modern.common

import com.campsite1191.cove.smartyoutubetv2.common.R as CommonR

import android.widget.ImageView
import com.campsite1191.cove.R

/**
 * The Videos/Shorts toggle (modern_kind_toggle): the kind a grid shows, its videos or its shorts, by its icon.
 */
object ModernKindToggle {
    @JvmStatic
    fun show(toggle: ImageView, isShorts: Boolean) {
        toggle.setImageResource(if (isShorts) R.drawable.modern_ic_shorts else R.drawable.modern_ic_smart_display)
        toggle.contentDescription = toggle.context.getString(
            if (isShorts) CommonR.string.header_shorts else CommonR.string.context_menu_videos,
        )
    }
}
