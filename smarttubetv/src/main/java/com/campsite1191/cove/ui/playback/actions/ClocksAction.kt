package com.campsite1191.cove.ui.playback.actions

import android.content.Context

/**
 * Whether the top right corner clocks (the clock and the ending time) show and hide with the controls, for the video playing. On:
 * they auto-hide.
 */
class ClocksAction(context: Context) : TwoStateAction(
    context,
    // Nothing on a long press
    com.campsite1191.cove.smartyoutubetv2.common.R.id.action_clocks,
    com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_clocks,
    false
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.action_auto_hide_clocks)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.action_always_show_clocks)
        setLabels(labels)
    }
}
