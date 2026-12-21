package com.campsite1191.cove.media.youtubeapi.videocategory

import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoChannel

internal data class VideoChannelItem(override val channelId: String, override val handle: String, override val title: String?) : VideoChannel {
}
