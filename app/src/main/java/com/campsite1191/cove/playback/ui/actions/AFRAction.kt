package com.campsite1191.cove.playback.ui.actions

import android.content.Context

class AFRAction(context: Context) :
    TwoStateAction(
        context,
        com.campsite1191.cove.R.id.action_afr,
        com.campsite1191.cove.R.drawable.action_afr
    ) {
    init {
        val label = context.getString(com.campsite1191.cove.R.string.auto_frame_rate)
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = label
        labels[TwoStateAction.INDEX_ON] = label
        updateLabels(labels)
    }
}
