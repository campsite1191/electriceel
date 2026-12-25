package com.campsite1191.cove.ui.components

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.Video

/**
 * Card kinds of a [Video], shared by the Compose card renderers.
 */
internal object VideoCardKinds {
    const val KIND_VIDEO = 0
    const val KIND_PLAYLIST = 1
    const val KIND_CHANNEL = 2
    const val KIND_TAB = 3

    fun kindOf(video: Video): Int {
        // A channel too, which opens a tab of its page: no avatar of its own
        if (video.channelTab != MediaItem.CHANNEL_TAB_NONE) {
            return KIND_TAB
        }

        // Channels section with the old look: the channels are items of the uploads group.
        // Blocked channels section: also a channel blocked by its name alone, without the id (the same round tile as the others).
        if (video.isChannel() || (!video.hasVideo() && (video.belongsToChannelUploads() || video.belongsToBlockedChannels()))) {
            return KIND_CHANNEL
        }

        if (!video.hasVideo() && (video.hasPlaylist() || video.isPlaylistAsChannel() || video.isMix())) {
            return KIND_PLAYLIST
        }

        return KIND_VIDEO
    }
}
