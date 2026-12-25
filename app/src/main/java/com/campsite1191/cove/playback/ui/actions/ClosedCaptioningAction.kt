package com.campsite1191.cove.playback.ui.actions

import android.content.Context

/**
 * An action for displaying a CC (Closed Captioning) icon.
 *
 * The player's settings and the modern action styles are keyed by its id.
 */
class ClosedCaptioningAction(context: Context) :
    TwoStateAction(
        context,
        com.campsite1191.cove.R.id.action_closed_captioning,
        com.campsite1191.cove.R.drawable.ic_player_cc
    ) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.R.string.lb_playback_controls_closed_captioning_enable)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.R.string.lb_playback_controls_closed_captioning_disable)
        updateLabels(labels)
    }
}
