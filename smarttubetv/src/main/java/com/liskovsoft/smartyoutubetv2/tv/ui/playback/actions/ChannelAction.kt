package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Action

/**
 * An action for displaying a channel icon.
 */
class ChannelAction(context: Context) : PaddingAction(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel.toLong()) {
    init {
        val uncoloredDrawable: Drawable? = ContextCompat.getDrawable(context, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_channel)

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.liskovsoft.smartyoutubetv2.common.R.string.action_channel
            )
        )
    }
}
