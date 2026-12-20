package com.campsite1191.cove.youtubeapi.videocategory

import com.campsite1191.cove.mediaserviceinterfaces.data.VideoCategory

internal data class VideoCategoryItem(override val category: String, override val topics: List<String>?) : VideoCategory {
}
