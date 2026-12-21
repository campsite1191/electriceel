package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead

/**
 * Of a live stream whose formats have no URLs: from its SABR stream's head (see SabrLiveHead), as DashInfoHeaders is from a
 * format URL's headers
 */
class DashInfoSabr(head: SabrLiveHead) : DashInfoBase() {
    private val mLastSegmentNum: Int
    private val mStreamDurationMs: Long
    private val mLastSegmentTimeMs: Long

    init {
        if (head.headSequenceNumber <= 0 || head.headTimeMs <= 0) {
            // As the headers' parse fails: the dash info is asked again (see VideoInfoServiceBase#getDashInfo)
            throw IllegalStateException("No live head: $head")
        }

        mLastSegmentNum = head.headSequenceNumber
        mStreamDurationMs = head.headTimeMs
        mLastSegmentTimeMs = head.wallTimeMs
    }

    override fun getLastSegmentNum(): Int {
        return mLastSegmentNum
    }

    override fun getLastSegmentTimeMs(): Long {
        return mLastSegmentTimeMs
    }

    override fun getStreamDurationMs(): Long {
        return mStreamDurationMs
    }
}
