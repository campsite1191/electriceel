package com.liskovsoft.mediaserviceinterfaces.data

interface ChapterItem {
    fun getTitle(): String?
    fun getStartTimeMs(): Long
    fun getCardImageUrl(): String?
}
