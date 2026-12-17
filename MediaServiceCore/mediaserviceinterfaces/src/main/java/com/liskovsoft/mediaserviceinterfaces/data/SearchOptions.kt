package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface SearchOptions {
    companion object {
        const val UPLOAD_DATE_LAST_HOUR = 0b1
        const val UPLOAD_DATE_TODAY = 0b10
        const val UPLOAD_DATE_THIS_WEEK = 0b100
        const val UPLOAD_DATE_THIS_MONTH = 0b1000
        const val UPLOAD_DATE_THIS_YEAR = 0b10000

        const val DURATION_UNDER_4 = 0b100000
        const val DURATION_BETWEEN_4_20 = 0b1000000
        const val DURATION_OVER_20 = 0b10000000

        const val TYPE_VIDEO = 0b100000000
        const val TYPE_CHANNEL = 0b1000000000
        const val TYPE_PLAYLIST = 0b10000000000
        const val TYPE_MOVIE = 0b100000000000

        const val FEATURE_LIVE = 0b1000000000000
        const val FEATURE_4K = 0b10000000000000
        const val FEATURE_HDR = 0b100000000000000

        const val SORT_BY_RELEVANCE = 0b1000000000000000
        const val SORT_BY_UPLOAD_DATE = 0b10000000000000000
        const val SORT_BY_VIEW_COUNT = 0b100000000000000000
        const val SORT_BY_RATING = 0b1000000000000000000
    }
}
