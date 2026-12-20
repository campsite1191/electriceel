package com.campsite1191.cove.youtubeapi.videocategory

import com.campsite1191.cove.mediaserviceinterfaces.data.VideoChannel

internal data class VideoChannelItem(override val channelId: String, override val handle: String, override val title: String?) : VideoChannel {
}
