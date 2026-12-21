package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class Chip {
    @JsonPath("$.text.simpleText")
    private var mTitle: String? = null

    @JsonPath("$.content.horizontalListRenderer.continuations[0].reloadContinuationData.continuation")
    private var mReloadPageKey: String? = null

    @JsonPath("$.content.horizontalListRenderer.continuations[0].nextContinuationData.continuation")
    private var mNextPageKey: String? = null

    // Next section presents only inside suggestions
    @JsonPath("$.content.horizontalListRenderer.items[*]")
    private var mItemWrappers: List<ItemWrapper>? = null

    fun getTitle(): String? = mTitle

    fun getReloadPageKey(): String? = mReloadPageKey

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers
}
