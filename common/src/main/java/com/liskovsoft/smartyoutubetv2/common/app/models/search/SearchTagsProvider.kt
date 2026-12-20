package com.liskovsoft.smartyoutubetv2.common.app.models.search

import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag

interface SearchTagsProvider {
    fun interface ResultsCallback {
        fun onResults(results: List<Tag>?)
    }

    fun search(query: String?, callback: ResultsCallback?)
}
