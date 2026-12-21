package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class SectionTab {
    @JsonPath("$.title")
    private var title: String? = null

    @JsonPath("$.endpoint.browseEndpoint.browseId")
    private var browseId: String? = null

    /**
     * Sections == Rows in web app version
     */
    @JsonPath("$.content.tvSurfaceContentRenderer.content.sectionListRenderer.contents[*].shelfRenderer")
    private var mSections: List<Section>? = null

    @JsonPath("$.content.tvSurfaceContentRenderer.content.sectionListRenderer.continuations[0].nextContinuationData.continuation")
    private var mNextPageKey: String? = null

    @JsonPath("$.content.tvSurfaceContentRenderer.continuation.reloadContinuationData.continuation")
    private var mReloadPageKey: String? = null

    fun getTitle(): String? = title

    fun getBrowseId(): String? = browseId

    fun getSections(): List<Section>? = mSections

    fun getNextPageKey(): String? = mNextPageKey

    fun getReloadPageKey(): String? = mReloadPageKey

    fun isEmpty(): Boolean = mSections == null
}
