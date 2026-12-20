package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context

class SoundOffAction(context: Context) : TwoStateAction(
    context,
    com.liskovsoft.smartyoutubetv2.common.R.id.action_sound_off,
    com.liskovsoft.smartyoutubetv2.common.R.drawable.action_sound_off
) {
    init {
        val label = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_sound_off)
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = label
        labels[TwoStateAction.INDEX_ON] = label
        setLabels(labels)
    }
}
