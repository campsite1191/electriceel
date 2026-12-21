package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.v2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Section
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class TwoColumnSection : Section() {
    @JsonPath("$.leftColumn.entityMetadataRenderer.title")
    private var mTitle: TextItem? = null

    /**
     * New type of playlist. Example: type in search page: "Сто лучших клипов 90-х"
     */
    @JsonPath("$.rightColumn.playlistVideoListRenderer.contents[*]")
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath("$.rightColumn.playlistVideoListRenderer.continuations[0].nextContinuationData.continuation")
    private var mNextPageKey2: String? = null

    override fun getTitle(): String? {
        return Helpers.toString(mTitle!!.getText())
    }

    override fun getNextPageKey(): String? = mNextPageKey2

    override fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers
}
