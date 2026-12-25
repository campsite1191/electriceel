package com.campsite1191.cove.playback.ui.actions

import android.content.Context

class ThumbsDownAction(context: Context) :
    TwoStateAction(
        context,
        com.campsite1191.cove.R.id.action_thumbs_down,
        com.campsite1191.cove.R.drawable.ic_player_thumb_down,
        false
    ) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.R.string.action_dislike)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.R.string.action_disliked)
        updateLabels(labels)
    }
}
