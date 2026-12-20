package com.liskovsoft.youtubeapi.block.data

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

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
