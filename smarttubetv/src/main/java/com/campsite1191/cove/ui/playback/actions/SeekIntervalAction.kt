package com.campsite1191.cove.ui.playback.actions

import android.content.Context
import androidx.leanback.widget.Action

/**
 * An action for sharing a video link.
 */
class SeekIntervalAction(context: Context) : Action(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_seek_interval.toLong()) {
    init {
        val uncoloredDrawable = androidx.core.content.ContextCompat.getDrawable(
            context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_seek_interval
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.campsite1191.cove.smartyoutubetv2.common.R.string.seek_interval
            )
        )
    }
}
