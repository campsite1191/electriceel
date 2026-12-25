package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead

/**
 * Of a live stream whose formats have no URLs: from its SABR stream's head (see SabrLiveHead), as DashInfoHeaders is from a
 * format URL's headers
 */
class DashInfoSabr(head: SabrLiveHead) : DashInfoBase() {
    private val lastSegmentNumValue: Int
    private val streamDurationMsValue: Long
    private val lastSegmentTimeMsValue: Long

    init {
        if (head.headSequenceNumber <= 0 || head.headTimeMs <= 0) {
            // As the headers' parse fails: the dash info is asked again (see VideoInfoServiceBase#getDashInfo)
            throw IllegalStateException("No live head: $head")
        }

        lastSegmentNumValue = head.headSequenceNumber
        streamDurationMsValue = head.headTimeMs
        lastSegmentTimeMsValue = head.wallTimeMs
    }

    override val lastSegmentNum: Int get() = lastSegmentNumValue

    override val lastSegmentTimeMs: Long get() = lastSegmentTimeMsValue

    override val streamDurationMs: Long get() = streamDurationMsValue
}
