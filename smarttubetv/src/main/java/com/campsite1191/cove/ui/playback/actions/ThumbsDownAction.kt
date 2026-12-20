package com.campsite1191.cove.ui.playback.actions

import android.content.Context

class ThumbsDownAction(context: Context) : TwoStateAction(
    context,
    com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_down,
    androidx.leanback.R.drawable.lb_ic_thumb_down,
    false
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.action_dislike)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.action_disliked)
        setLabels(labels)
    }
}
