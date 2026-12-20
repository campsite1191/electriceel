package com.liskovsoft.mediaserviceinterfaces.data

interface ChatItem {
    fun getId(): String?
    fun getMessage(): String?
    fun getAuthorName(): String?
    fun getAuthorPhoto(): String?
}
