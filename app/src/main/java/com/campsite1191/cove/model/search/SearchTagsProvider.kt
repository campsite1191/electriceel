package com.campsite1191.cove.model.search

import com.campsite1191.cove.model.search.vineyard.Tag

interface SearchTagsProvider {
    fun interface ResultsCallback {
        fun onResults(results: List<Tag>?)
    }

    fun search(query: String?, callback: ResultsCallback?)
}
