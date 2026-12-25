package com.campsite1191.cove.ui.browse

import com.campsite1191.cove.model.Video

enum class FeedFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    SHORTS("Shorts"),
    UNWATCHED("Unwatched"),
    LIVE("Live");

    fun matches(video: Video): Boolean = when (this) {
        ALL -> true
        VIDEOS -> !video.isShorts && !video.isLive
        SHORTS -> video.isShorts
        UNWATCHED -> video.percentWatched <= 0f
        LIVE -> video.isLive
    }
}
