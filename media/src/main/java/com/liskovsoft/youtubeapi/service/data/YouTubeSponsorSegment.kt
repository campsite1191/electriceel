package com.liskovsoft.youtubeapi.service.data

import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import com.liskovsoft.youtubeapi.block.data.Segment
import com.liskovsoft.youtubeapi.block.data.SegmentList

class YouTubeSponsorSegment : SponsorSegment {
    private var mStartMs: Long = 0
    private var mEndMs: Long = 0
    private var mCategory: String? = null
    private var mAction: String? = null

    override fun getStartMs(): Long = mStartMs

    override fun getEndMs(): Long = mEndMs

    override fun getCategory(): String? = mCategory

    override fun getAction(): String? = mAction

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
