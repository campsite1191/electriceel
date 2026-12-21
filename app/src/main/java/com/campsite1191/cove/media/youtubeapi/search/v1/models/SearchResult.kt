package com.campsite1191.cove.media.youtubeapi.search.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class SearchResult {
    /**
     * Search result with multiple rows
     */
    @JsonPath("$.contents.sectionListRenderer.contents[*]")
    private var mSections: List<SearchSection>? = null

    /**
     * Presents even when there is no results
     */
    @JsonPath("$.estimatedResults")
    private var mEstimatedResults: String? = null

    fun getNextPageKey(): String? {
        return if (mSections != null && mSections!!.isNotEmpty()) mSections!![0].getNextPageKey() else null
    }

    fun getItemWrappers(): List<ItemWrapper>? {
        return if (mSections != null && mSections!!.isNotEmpty()) mSections!![0].getItemWrappers() else null
    }

    fun getSections(): List<SearchSection>? = mSections

    fun getEstimatedResults(): String? = mEstimatedResults
}
