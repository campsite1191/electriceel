package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.models.search.vineyard.Tag

interface SearchView {
    fun updateSearch(group: VideoGroup)
    fun clearSearch()
    fun clearSearchTags()
    fun removeSearchTag(tag: Tag)
    fun setTagsProvider(provider: MediaServiceSearchTagProvider)
    fun showProgressBar(show: Boolean)
    fun startSearch(searchText: String)
    val searchText: String
    fun startVoiceRecognition()
    fun finishReally()

    /**
     * Any search filter or sort order other than the default is set
     */
    fun setSearchOptionsActive(active: Boolean)
}
