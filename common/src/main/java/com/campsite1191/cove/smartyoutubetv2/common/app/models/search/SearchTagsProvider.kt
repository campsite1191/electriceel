package com.campsite1191.cove.smartyoutubetv2.common.app.models.search

import com.campsite1191.cove.smartyoutubetv2.common.app.models.search.vineyard.Tag

interface SearchTagsProvider {
    fun interface ResultsCallback {
        fun onResults(results: List<Tag>?)
    }

    fun search(query: String?, callback: ResultsCallback?)
}
