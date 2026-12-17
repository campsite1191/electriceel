package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface FeedbackReasons {
    val title: String?
    val items: List<FeedbackItem?>?

    @JvmSuppressWildcards
    interface FeedbackItem {
        val title: String?
        val token: String?
    }
}
