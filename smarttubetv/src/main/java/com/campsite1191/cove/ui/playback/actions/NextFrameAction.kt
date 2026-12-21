package com.campsite1191.cove.ui.playback.actions

import android.content.Context
import androidx.leanback.widget.Action

/**
 * An action for pausing and showing the next frame.
 */
class NextFrameAction(context: Context) : Action(com.campsite1191.cove.R.id.action_next_frame.toLong()) {
    init {
        val uncoloredDrawable = androidx.core.content.ContextCompat.getDrawable(
            context, com.campsite1191.cove.R.drawable.action_next_frame
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.campsite1191.cove.R.string.action_next_frame
            )
        )
    }
}
