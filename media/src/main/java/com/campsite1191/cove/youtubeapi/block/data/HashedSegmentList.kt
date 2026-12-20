package com.campsite1191.cove.youtubeapi.block.data

import com.campsite1191.cove.googlecommon.common.converters.jsonpath.JsonPath

/**
 * The answer to a hashed skipSegments request: every video whose id hash begins with the prefix
 */
class HashedSegmentList {
    @JsonPath("$[*]")
    private var mEntries: List<HashedSegments>? = null

    fun getEntries(): List<HashedSegments>? = mEntries
}
