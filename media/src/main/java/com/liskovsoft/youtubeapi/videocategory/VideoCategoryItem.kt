package com.liskovsoft.youtubeapi.videocategory

import com.liskovsoft.mediaserviceinterfaces.data.VideoCategory

internal data class VideoCategoryItem(override val category: String, override val topics: List<String>?) : VideoCategory {
}
