package com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

open class AdaptiveVideoFormat : VideoFormat() {
    class Range {
        @JsonPath("$.start")
        private var start: String? = null

        @JsonPath("$.end")
        private var end: String? = null

        override fun toString(): String {
            if (start == null || end == null) {
                return ""
            }

            return String.format("%s-%s", start, end)
        }
    }

    @JsonPath("$.indexRange")
    private var mIndexRange: Range? = null

    @JsonPath("$.initRange")
    private var mInitRange: Range? = null

    private var mIndex: String? = null
    private var mInit: String? = null

    fun getIndex(): String? {
        if (mIndex == null && mIndexRange != null) {
            mIndex = mIndexRange.toString()
        }

        return mIndex
    }

    fun setIndex(index: String?) {
        mIndex = index
    }

    fun getInit(): String? {
        if (mInit == null && mInitRange != null) {
            mInit = mInitRange.toString()
        }

        return mInit
    }

    fun setInit(init: String?) {
        mInit = init
    }

    fun getIndexRange(): Range? {
        return mIndexRange
    }

    fun getInitRange(): Range? {
        return mInitRange
    }
}
