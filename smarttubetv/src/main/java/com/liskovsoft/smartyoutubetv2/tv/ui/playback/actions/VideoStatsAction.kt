package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context

class VideoStatsAction(context: Context) : TwoStateAction(
    context,
    com.liskovsoft.smartyoutubetv2.common.R.id.action_video_stats,
    com.liskovsoft.smartyoutubetv2.common.R.drawable.action_video_stats,
    false
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.player_tweaks)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.player_tweaks)
        setLabels(labels)
    }
}
