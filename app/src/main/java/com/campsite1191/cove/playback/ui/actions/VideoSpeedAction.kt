package com.campsite1191.cove.playback.ui.actions

import android.content.Context

class VideoSpeedAction(context: Context) :
    TwoStateAction(
        context,
        com.campsite1191.cove.R.id.action_video_speed,
        com.campsite1191.cove.R.drawable.action_video_speed
    ) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.R.string.action_video_speed)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.R.string.action_video_speed)
        updateLabels(labels)
    }
}
