package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.media.youtubeapi.block.data.Segment
import com.campsite1191.cove.media.youtubeapi.block.data.SegmentList

class YouTubeSponsorSegment : SponsorSegment {
    private var mStartMs: Long = 0
    private var mEndMs: Long = 0
    private var mCategory: String? = null
    private var mAction: String? = null

    override val startMs: Long get() = mStartMs

    override val endMs: Long get() = mEndMs

    override val category: String? get() = mCategory

    override val action: String? get() = mAction

    companion object {
        @JvmStatic
        fun from(segmentList: SegmentList?): List<SponsorSegment>? {
            if (segmentList == null || segmentList.getSegments() == null) {
                return null
            }

            val result: MutableList<SponsorSegment> = ArrayList()

            for (segment in segmentList.getSegments()!!) {
                val sponsorSegment = YouTubeSponsorSegment()
                sponsorSegment.mStartMs = (segment.getStart() * 1_000).toLong()
                sponsorSegment.mEndMs = (segment.getEnd() * 1_000).toLong()
                sponsorSegment.mCategory = segment.getCategory()
                sponsorSegment.mAction = segment.getActionType()
                result.add(sponsorSegment)
            }

            return result
        }
    }
}
