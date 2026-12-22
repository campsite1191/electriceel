package com.campsite1191.cove.media.youtubeapi.search.v2.gen

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class SearchTags {
    @JsonPath("$[0]")
    private var mSearchQuery: String? = null

    @JsonPath("$[1][*][0]")
    private var mSearchTags: List<String>? = null

    /**
     * The account's own searches (search history) come with a link that removes them from it: "/complete/deleteitems?...&delq=tag&deltok=..."
     */
    @JsonPath("$[1][*][3].du")
    private var mDeleteUrls: List<String>? = null

    fun getSearchQuery(): String? = mSearchQuery

    val searchTags: List<String>?
        get() = mSearchTags

    val deleteUrls: List<String>?
        get() = mDeleteUrls
}
