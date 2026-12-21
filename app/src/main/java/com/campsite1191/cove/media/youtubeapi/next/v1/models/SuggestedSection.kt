package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Chip
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class SuggestedSection {
    @JsonPath("$.title.runs[0].text", "$.title.simpleText")
    private var mTitle: String? = null

    @JsonPath("$.content.horizontalListRenderer.items[*]")
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath("$.headerRenderer.chipCloudRenderer.chips[*].chipCloudChipRenderer")
    private var mChips: List<Chip>? = null

    @JsonPath("$.content.horizontalListRenderer.continuations[*].nextContinuationData.continuation")
    private var mNextPageKey: List<String>? = null

    fun getTitle(): String? = mTitle

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getChips(): List<Chip>? = mChips

    fun getNextPageKey(): String? {
        val nextPageKey = mNextPageKey

        if (nextPageKey == null || nextPageKey.isEmpty()) {
            return null
        }

        return nextPageKey[0]
    }
}
