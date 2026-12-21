package com.campsite1191.cove.ui.playback.actions

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Action

/**
 * An action for displaying a channel icon.
 */
class ChannelAction(context: Context) : PaddingAction(com.campsite1191.cove.R.id.action_channel.toLong()) {
    init {
        val uncoloredDrawable: Drawable? = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_channel)

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.campsite1191.cove.R.string.action_channel
            )
        )
    }
}
