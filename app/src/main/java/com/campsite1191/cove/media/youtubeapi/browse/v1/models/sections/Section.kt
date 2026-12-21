package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

open class Section {
    @JsonPath(
        "$.title",
        "$.headerRenderer.shelfHeaderRenderer.title",
        "$.headerRenderer.shelfHeaderRenderer.avatarLockup.avatarLockupRenderer.title"
    )
    private var mTitle: TextItem? = null

    @JsonPath("$.headerRenderer.chipCloudRenderer.chips[*].chipCloudChipRenderer")
    private var mChips: List<Chip>? = null

    @JsonPath("$.content.horizontalListRenderer.items[*]")
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath("$.content.horizontalListRenderer.continuations[0].nextContinuationData.continuation")
    private var mNextPageKey: String? = null

    open fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    open fun getNextPageKey(): String? = mNextPageKey

    open fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getChips(): List<Chip>? = mChips
}
