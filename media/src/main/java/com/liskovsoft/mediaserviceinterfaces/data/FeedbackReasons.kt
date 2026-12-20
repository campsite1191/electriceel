package com.liskovsoft.mediaserviceinterfaces.data

interface FeedbackReasons {
    fun getTitle(): String?
    fun getItems(): List<FeedbackItem>?

    interface FeedbackItem {
        fun getTitle(): String?
        fun getToken(): String?
    }
}
