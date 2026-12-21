package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface FeedbackReasons {
    val title: String?
    val items: List<FeedbackItem>?

    interface FeedbackItem {
        val title: String?
        val token: String?
    }
}
