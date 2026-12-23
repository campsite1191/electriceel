package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow

/**
 * An action for displaying a PIP icon.
 */
class PlaybackQueueAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_playback_queue) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_queue)
        label1 = context.getString(com.campsite1191.cove.R.string.action_playback_queue)
    }
}
