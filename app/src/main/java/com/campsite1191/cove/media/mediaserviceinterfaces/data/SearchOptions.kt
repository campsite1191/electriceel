package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface SearchOptions {
    companion object {
        const val UPLOAD_DATE_LAST_HOUR = 0x1
        const val UPLOAD_DATE_TODAY = 0x2
        const val UPLOAD_DATE_THIS_WEEK = 0x4
        const val UPLOAD_DATE_THIS_MONTH = 0x8
        const val UPLOAD_DATE_THIS_YEAR = 0x10

        const val DURATION_UNDER_4 = 0x20
        const val DURATION_BETWEEN_4_20 = 0x40
        const val DURATION_OVER_20 = 0x80

        const val TYPE_VIDEO = 0x100
        const val TYPE_CHANNEL = 0x200
        const val TYPE_PLAYLIST = 0x400
        const val TYPE_MOVIE = 0x800

        const val FEATURE_LIVE = 0x1000
        const val FEATURE_4K = 0x2000
        const val FEATURE_HDR = 0x4000

        const val SORT_BY_RELEVANCE = 0x8000
        const val SORT_BY_UPLOAD_DATE = 0x10000
        const val SORT_BY_VIEW_COUNT = 0x20000
        const val SORT_BY_RATING = 0x40000
    }
}
