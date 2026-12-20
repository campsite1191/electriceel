package com.liskovsoft.mediaserviceinterfaces.data

interface FeedbackEndpoint {
    fun getPanelId(): String
    fun getParams(): String
}
