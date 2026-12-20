package com.liskovsoft.mediaserviceinterfaces.data

interface DislikeData {
    fun getVideoId(): String?
    fun getLikeCount(): String?
    fun getDislikeCount(): String?
    fun getViewCount(): Long
}
