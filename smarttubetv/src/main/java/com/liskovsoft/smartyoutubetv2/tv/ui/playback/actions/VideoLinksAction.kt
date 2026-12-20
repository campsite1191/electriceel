package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context
import androidx.leanback.widget.Action

/**
 * An action for the links of the video description to other videos.
 */
class VideoLinksAction(context: Context) : Action(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links.toLong()) {
    init {
        val uncoloredDrawable = androidx.core.content.ContextCompat.getDrawable(
            context, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_video_links
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.liskovsoft.smartyoutubetv2.common.R.string.action_video_links
            )
        )
    }
}
