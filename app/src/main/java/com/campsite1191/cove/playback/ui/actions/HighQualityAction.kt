package com.campsite1191.cove.playback.ui.actions

import android.content.Context

/**
 * An action for displaying a HQ (High Quality) icon.
 *
 * Its id is the Leanback one: the player's settings and the modern action styles are keyed by it.
 */
class HighQualityAction(context: Context) : PlaybackAction(androidx.leanback.R.id.lb_control_high_quality) {
    init {
        icon = ActionHelpers.getStyledDrawable(
            context,
            androidx.leanback.R.styleable.lbPlaybackControlsActionIcons_high_quality
        )
        label1 = context.getString(com.campsite1191.cove.R.string.playback_settings)
    }
}
