package com.campsite1191.cove.view

import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.model.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.model.search.vineyard.Tag

interface SearchView {
    fun updateSearch(group: VideoGroup)
    fun clearSearch()
    fun clearSearchTags()
    fun removeSearchTag(tag: Tag)
    fun setTagsProvider(provider: MediaServiceSearchTagProvider)
    fun showProgressBar(show: Boolean)
    fun startSearch(searchText: String?)
    val searchText: String
    fun startVoiceRecognition()
    fun finishReally()

    /**
     * Any search filter or sort order other than the default is set
     */
    fun setSearchOptionsActive(active: Boolean)

    /**
     * The search request failed
     */
    fun showSearchError() {
        // Optional for existing views
    }
}
