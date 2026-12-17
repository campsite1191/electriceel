package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface ChatItem {
    val id: String?
    val message: String?
    val authorName: String?
    val authorPhoto: String?
}
