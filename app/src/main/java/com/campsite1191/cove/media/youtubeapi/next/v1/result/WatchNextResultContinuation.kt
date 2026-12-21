package com.campsite1191.cove.media.youtubeapi.next.v1.result

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class WatchNextResultContinuation {
    @JsonPath("$.continuationContents.horizontalListContinuation.items[*]")
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath(
        "$.continuationContents.horizontalListContinuation.continuations[0].nextContinuationData.continuation",
        "$.continuationContents.horizontalListContinuation.continuations[1].nextContinuationData.continuation"
    )
    private var mNextPageKey: String? = null

    /**
     * Marker field to avoid json parser empty result warning.<br/>
     * It appeared when we reached end of the list.<br/>
     */
    @JsonPath("$.contents.singleColumnWatchNextResults.results.results.trackingParams")
    private var mTrackingParams: String? = null

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers
}
