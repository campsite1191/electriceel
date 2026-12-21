package com.campsite1191.cove.media.youtubeapi.videoinfo.models

interface DashInfo {
    fun getSegmentDurationUs(): Int
    fun getStartTimeMs(): Long
    fun getStartSegmentNum(): Int

    /**
     * Media time of the start segment (see getStartSegmentNum), -1 when unknown
     */
    fun getStartSegmentTimeUs(): Long
    fun isSeekable(): Boolean
}
