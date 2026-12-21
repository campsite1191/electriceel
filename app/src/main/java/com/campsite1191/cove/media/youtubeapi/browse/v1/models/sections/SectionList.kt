package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.v2.TwoColumnSection
import java.util.Collections

/**
 * Used as Channel content
 */
class SectionList {
    /**
     * Sections == Rows in web app version
     */
    @JsonPath("$.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content.sectionListRenderer.contents[*].shelfRenderer")
    private var mSections: List<Section>? = null

    /**
     * New type of playlist. Example: type in search page: "Сто лучших клипов 90-х"
     */
    @JsonPath("$.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content.twoColumnRenderer")
    private var mTwoColumnSection: TwoColumnSection? = null

    @JsonPath("$.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content.sectionListRenderer.continuations[0].nextContinuationData.continuation")
    private var mNextPageKey: String? = null

    @JsonPath("$.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.continuation.reloadContinuationData.continuation")
    private var mReloadPageKey: String? = null

    fun getSections(): List<Section>? {
        val sections = mSections
        if (sections != null) {
            return sections
        }

        val twoColumnSection = mTwoColumnSection ?: return null
        return Collections.singletonList(twoColumnSection)
    }

    fun getNextPageKey(): String? = mNextPageKey

    fun getReloadPageKey(): String? = mReloadPageKey
}
