package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.media.youtubeapi.block.data.Segment
import com.campsite1191.cove.media.youtubeapi.block.data.SegmentList

class YouTubeSponsorSegment : SponsorSegment {
    private var startMsValue: Long = 0
    private var endMsValue: Long = 0
    private var categoryValue: String? = null
    private var actionValue: String? = null

    override val startMs: Long get() = startMsValue

    override val endMs: Long get() = endMsValue

    override val category: String? get() = categoryValue

    override val action: String? get() = actionValue

    companion object {
        fun from(segmentList: SegmentList?): List<SponsorSegment>? {
            if (segmentList == null || segmentList.segmentsProp == null) {
                return null
            }

            val result: MutableList<SponsorSegment> = ArrayList()

            for (segment in requireNotNull(segmentList.segmentsProp)) {
                val sponsorSegment = YouTubeSponsorSegment()
                sponsorSegment.startMsValue = (segment.startValue * 1_000).toLong()
                sponsorSegment.endMsValue = (segment.endValue * 1_000).toLong()
                sponsorSegment.categoryValue = segment.categoryProp
                sponsorSegment.actionValue = segment.actionTypeProp
                result.add(sponsorSegment)
            }

            return result
        }
    }
}
