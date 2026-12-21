package com.campsite1191.cove.media.youtubeapi.search.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class SearchTags {
    @JsonPath("$[0]")
    private var mSearchQuery: String? = null

    @JsonPath("$[1][*][0]")
    private var mSearchTags: List<String>? = null

    fun getSearchQuery(): String? = mSearchQuery

    fun getSearchTags(): List<String>? = mSearchTags
}
