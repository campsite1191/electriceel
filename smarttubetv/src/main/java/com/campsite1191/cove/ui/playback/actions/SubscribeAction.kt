package com.campsite1191.cove.ui.playback.actions

import android.content.Context

/**
 * An action for displaying subscribe states.
 */
class SubscribeAction(context: Context) : TwoStateAction(
    context,
    com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe,
    com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_subscribe
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.unsubscribed_from_channel)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.subscribed_to_channel)
        setLabels(labels)
    }
}
