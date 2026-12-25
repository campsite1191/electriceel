package com.campsite1191.cove.playback.ui.actions

import android.content.Context

class PlaylistAddAction(context: Context) :
    TwoStateAction(
        context,
        com.campsite1191.cove.R.id.action_playlist_add,
        com.campsite1191.cove.R.drawable.action_playlist_add,
        false
    ) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.campsite1191.cove.R.string.action_playlist_add)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.campsite1191.cove.R.string.action_playlist_remove)
        updateLabels(labels)
    }
}
