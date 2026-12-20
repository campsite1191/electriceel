package com.liskovsoft.youtubeapi.search.v1.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath
import com.liskovsoft.googlecommon.common.models.V2.TextItem
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.common.models.items.ItemWrapper

class SearchSection {
    @JsonPath(
        "$.shelfRenderer.headerRenderer.shelfHeaderRenderer.avatarLockup.avatarLockupRenderer.title", // V4
        "$.shelfRenderer.headerRenderer.shelfHeaderRenderer.title", // V3
        "$.itemSectionRenderer.header.itemSectionHeaderRenderer.title",
        "$.itemSectionRenderer.contents[0].shelfRenderer.headerRenderer.shelfHeaderRenderer.title"
    )
    private var mTitle: TextItem? = null

    @JsonPath(
        "$.shelfRenderer.content.horizontalListRenderer.items[*]", // V3
        "$.itemSectionRenderer.contents[0].shelfRenderer.content.horizontalListRenderer.items[*]",
        "$.itemSectionRenderer.contents[*]"
    )
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath(
        "$.shelfRenderer.content.horizontalListRenderer.continuations[0].nextContinuationData.continuation", // V3
        "$.itemSectionRenderer.continuations[0].nextContinuationData.continuation"
    )
    private var mNextPageKey: String? = null

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers
}
