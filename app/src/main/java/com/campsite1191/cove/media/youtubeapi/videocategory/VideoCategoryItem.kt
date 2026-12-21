package com.campsite1191.cove.media.youtubeapi.videocategory

import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoCategory

internal data class VideoCategoryItem(override val category: String, override val topics: List<String>?) : VideoCategory {
}
