package com.campsite1191.cove.ui.playback.actions

import android.content.Context
import androidx.leanback.widget.Action

/**
 * An action for displaying a PIP icon.
 */
class VideoInfoAction(context: Context) : Action(com.campsite1191.cove.R.id.action_info.toLong()) {
    init {
        val uncoloredDrawable = androidx.core.content.ContextCompat.getDrawable(
            context, com.campsite1191.cove.R.drawable.action_info
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.campsite1191.cove.R.string.action_video_info
            )
        )
    }
}
