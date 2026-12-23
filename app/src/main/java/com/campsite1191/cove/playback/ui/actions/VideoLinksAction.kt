package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow

/**
 * An action for the links of the video description to other videos.
 */
class VideoLinksAction(context: Context) : PlaybackAction(com.campsite1191.cove.R.id.action_video_links) {
    init {
        icon = ContextCompat.getDrawable(context, com.campsite1191.cove.R.drawable.action_video_links)
        label1 = context.getString(com.campsite1191.cove.R.string.action_video_links)
    }
}
