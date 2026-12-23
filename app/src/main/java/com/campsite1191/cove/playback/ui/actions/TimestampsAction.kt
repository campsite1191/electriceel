package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow

/**
 * An action for the time codes of the video description.
 */
class TimestampsAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_timestamps) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_timestamps)
        label1 = context.getString(com.campsite1191.cove.R.string.action_timestamps)
    }
}
