package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context

class PlaylistAddAction(context: Context) : TwoStateAction(
    context,
    com.liskovsoft.smartyoutubetv2.common.R.id.action_playlist_add,
    com.liskovsoft.smartyoutubetv2.common.R.drawable.action_playlist_add,
    false
) {
    init {
        val labels = arrayOfNulls<String>(2)
        // Note, labels denote the action taken when clicked
        labels[TwoStateAction.INDEX_OFF] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_playlist_add)
        labels[TwoStateAction.INDEX_ON] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_playlist_remove)
        setLabels(labels)
    }
}
