package com.campsite1191.cove.media.youtubeapi.block.data

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class SegmentList {
    @JsonPath("$[*]")
    private var mSegments: List<Segment>? = null

    fun getSegments(): List<Segment>? = mSegments

    companion object {
        @JvmStatic
        fun from(segments: List<Segment>?): SegmentList {
            val list = SegmentList()
            list.mSegments = segments
            return list
        }
    }
}
