package com.campsite1191.cove.media.youtubeapi.videoinfo.models

interface DashInfo {
    val segmentDurationUsProp: Int
    val startTimeMsValue: Long
    val startSegmentNumProp: Int

    /**
     * Media time of the start segment (see getStartSegmentNum), -1 when unknown
     */
    val startSegmentTimeUs: Long
    fun isSeekable(): Boolean
}
