package com.campsite1191.cove.ui.playback.actions

import android.content.Context

/**
 * An action for displaying a CC (Closed Captioning) icon.
 */
class ClosedCaptioningAction(context: Context) : TwoStateAction(
    context,
    androidx.leanback.R.id.lb_control_closed_captioning,
    androidx.leanback.R.drawable.lb_ic_cc
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.lb_playback_controls_closed_captioning_enable)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.lb_playback_controls_closed_captioning_disable)
        setLabels(labels)
    }
}
