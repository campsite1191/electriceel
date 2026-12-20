package com.liskovsoft.mediaserviceinterfaces.data

interface NotificationState {
    fun isSelected(): Boolean
    fun getTitle(): String?
}
