package com.campsite1191.cove.media.youtubeapi.block.data

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class Segment {
    @JsonPath("$.category")
    private var mCategory: String? = null

    @JsonPath("$.actionType")
    private var mActionType: String? = null

    @JsonPath("$.segment[0]")
    private var mStart: Float = 0f

    @JsonPath("$.segment[1]")
    private var mEnd: Float = 0f

    @JsonPath("$.UUID")
    private var mUuid: String? = null

    fun getCategory(): String? = mCategory

    fun getStart(): Float = mStart

    fun getEnd(): Float = mEnd

    fun getUuid(): String? = mUuid

    fun getActionType(): String? = mActionType
}
