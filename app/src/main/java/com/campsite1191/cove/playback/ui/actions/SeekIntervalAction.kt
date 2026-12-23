package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow

/**
 * An action for sharing a video link.
 */
class SeekIntervalAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_seek_interval) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_seek_interval)
        label1 = context.getString(com.campsite1191.cove.R.string.seek_interval)
    }
}
