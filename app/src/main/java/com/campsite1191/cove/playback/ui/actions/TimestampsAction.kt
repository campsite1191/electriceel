package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.leanback.widget.Action

/**
 * An action for the time codes of the video description.
 */
class TimestampsAction(context: Context) : Action(com.campsite1191.cove.R.id.action_timestamps.toLong()) {
    init {
        val uncoloredDrawable = androidx.core.content.ContextCompat.getDrawable(
            context, com.campsite1191.cove.R.drawable.action_timestamps
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.campsite1191.cove.R.string.action_timestamps
            )
        )
    }
}
