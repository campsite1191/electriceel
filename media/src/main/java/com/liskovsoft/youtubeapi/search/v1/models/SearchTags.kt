package com.liskovsoft.youtubeapi.search.v1.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

class SearchTags {
    @JsonPath("$[0]")
    private var mSearchQuery: String? = null

    @JsonPath("$[1][*][0]")
    private var mSearchTags: List<String>? = null

    fun getSearchQuery(): String? = mSearchQuery

    fun getSearchTags(): List<String>? = mSearchTags
}
