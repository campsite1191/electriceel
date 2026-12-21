package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class SectionContinuation {
    @JsonPath(
        "$.continuationContents.horizontalListContinuation.items[*]",
        "$.continuationContents.playlistVideoListContinuation.contents[*]" // Two columns playlist (v2)
    )
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath(
        "$.continuationContents.horizontalListContinuation.continuations[0].nextContinuationData.continuation",
        "$.continuationContents.playlistVideoListContinuation.continuations[0].nextContinuationData.continuation" // Two columns playlist (v2)
    )
    private var mNextPageKey: String? = null

    /**
     * Generic wrapper if there's no continuation content
     */
    @JsonPath("$.responseContext.visitorData")
    private var mVisitorData: String? = null

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getVisitorData(): String? = mVisitorData
}
