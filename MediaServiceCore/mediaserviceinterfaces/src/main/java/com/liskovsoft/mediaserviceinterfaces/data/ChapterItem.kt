package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface ChapterItem {
    val title: String?
    val startTimeMs: Long
    val cardImageUrl: String?
}
