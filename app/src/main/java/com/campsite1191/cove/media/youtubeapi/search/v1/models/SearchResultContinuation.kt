package com.campsite1191.cove.media.youtubeapi.search.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class SearchResultContinuation {
    @JsonPath(
        // Tile items
        "$.continuationContents.sectionListContinuation.contents[0].shelfRenderer.content.horizontalListRenderer.items[*]", // V4
        "$.continuationContents.horizontalListContinuation.items[*]", // V3
        "$.continuationContents.itemSectionContinuation.contents[*]", // V2

        // Other items
        "$.continuationContents.sectionListContinuation.contents[0].itemSectionRenderer.contents[*]" // V7
    )
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath(
        "$.continuationContents.sectionListContinuation.contents[0].shelfRenderer.content.horizontalListRenderer.continuations[0].nextContinuationData.continuation", // V4
        "$.continuationContents.horizontalListContinuation.continuations[0].nextContinuationData.continuation", // V3
        "$.continuationContents.sectionListContinuation.contents[0].itemSectionRenderer.continuations[0].nextContinuationData.continuation",
        "$.continuationContents.itemSectionContinuation.continuations[0].nextContinuationData.continuation"
    )
    private var mNextPageKey: String? = null

    /**
     * Presents even when there is no results
     */
    @JsonPath("$.estimatedResults")
    private var mEstimatedResults: String? = null

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getNextPageKey(): String? = mNextPageKey

    fun getEstimatedResults(): String? = mEstimatedResults
}
