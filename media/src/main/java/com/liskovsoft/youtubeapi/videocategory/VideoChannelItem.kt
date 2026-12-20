package com.liskovsoft.youtubeapi.videocategory

import com.liskovsoft.mediaserviceinterfaces.data.VideoChannel

internal data class VideoChannelItem(override val channelId: String, override val handle: String, override val title: String?) : VideoChannel {
}
