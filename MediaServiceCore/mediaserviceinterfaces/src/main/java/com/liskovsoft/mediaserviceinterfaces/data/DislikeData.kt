package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface DislikeData {
    val videoId: String?
    val likeCount: String?
    val dislikeCount: String?
    val viewCount: Long
}
