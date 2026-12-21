package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class SectionTabContinuation {
    /**
     * Sections == Rows in web app version
     */
    @JsonPath("$.continuationContents.sectionListContinuation.contents[*].shelfRenderer")
    private var mSections: List<Section>? = null

    @JsonPath("$.continuationContents.sectionListContinuation.continuations[0].nextContinuationData.continuation")
    private var mNextPageKey: String? = null

    fun getSections(): List<Section>? = mSections

    fun getNextPageKey(): String? = mNextPageKey
}
