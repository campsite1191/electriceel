package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context

class VideoSpeedAction(context: Context) : TwoStateAction(
    context,
    com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed,
    com.liskovsoft.smartyoutubetv2.common.R.drawable.action_video_speed
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_video_speed)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_video_speed)
        setLabels(labels)
    }
}
