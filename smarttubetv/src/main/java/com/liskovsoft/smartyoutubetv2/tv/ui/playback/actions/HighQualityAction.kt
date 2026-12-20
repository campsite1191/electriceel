package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context
import androidx.leanback.widget.Action
import androidx.core.content.ContextCompat

/**
 * An action for displaying a HQ (High Quality) icon.
 */
class HighQualityAction(context: Context) : Action(androidx.leanback.R.id.lb_control_high_quality.toLong()) {
    init {
        val uncoloredDrawable = ActionHelpers.getStyledDrawable(
            context,
            androidx.leanback.R.styleable.lbPlaybackControlsActionIcons_high_quality
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.liskovsoft.smartyoutubetv2.common.R.string.playback_settings
            )
        )
    }
}
