package com.campsite1191.cove.playback.ui.actions

import android.content.Context

class SoundOffAction(context: Context) :
    TwoStateAction(
        context,
        com.campsite1191.cove.R.id.action_sound_off,
        com.campsite1191.cove.R.drawable.action_sound_off
    ) {
    init {
        val label = context.getString(com.campsite1191.cove.R.string.action_sound_off)
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = label
        labels[TwoStateAction.INDEX_ON] = label
        updateLabels(labels)
    }
}
