package com.campsite1191.cove.playback.ui.actions

import android.content.Context

/**
 * An action for displaying a CC (Closed Captioning) icon.
 *
 * Its id is the Leanback one: the player's settings and the modern action styles are keyed by it.
 */
class ClosedCaptioningAction(context: Context) :
    TwoStateAction(
        context,
        androidx.leanback.R.id.lb_control_closed_captioning,
        androidx.leanback.R.drawable.lb_ic_cc
    ) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.R.string.lb_playback_controls_closed_captioning_enable)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.R.string.lb_playback_controls_closed_captioning_disable)
        setLabels(labels)
    }
}
