package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow

/**
 * An action for pausing and showing the next frame.
 */
class NextFrameAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_next_frame) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_next_frame)
        label1 = context.getString(com.campsite1191.cove.R.string.action_next_frame)
    }
}
