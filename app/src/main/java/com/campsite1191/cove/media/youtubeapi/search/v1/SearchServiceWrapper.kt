package com.campsite1191.cove.media.youtubeapi.search.v1

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.media.youtubeapi.search.SearchTagStorage
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult

class SearchServiceWrapper : SearchService() {
    override fun getSearch(searchText: String): SearchResult? {
        saveTagIfNeeded(searchText)

        return super.getSearch(searchText)
    }

    override fun getSearch(searchText: String, options: Int): SearchResult? {
        saveTagIfNeeded(searchText)

        return super.getSearch(searchText, options)
    }

    override fun getSearchTags(searchText: String): List<String>? {
        val result = super.getSearchTags(searchText)

        if (result == null || result.isEmpty()) {
            return getTagsIfNeeded()
        }

        return result
    }

    override fun clearSearchHistory() {
        SearchTagStorage.clear()
    }

    override fun removeTag(tag: String?) {
        SearchTagStorage.removeTag(tag)
    }

    private fun getTagsIfNeeded(): List<String>? {
        if (GlobalPreferencesEntryPoint.isInitialized()) {
            return SearchTagStorage.tags
        }

        return null
    }

    private fun saveTagIfNeeded(searchText: String?) {
        if (GlobalPreferencesEntryPoint.isInitialized()) {
            SearchTagStorage.saveTag(searchText)
        }
    }

    companion object {
        private var sInstance: SearchServiceWrapper? = null

        @JvmStatic
        fun instance(): SearchServiceWrapper {
            if (sInstance == null) {
                sInstance = SearchServiceWrapper()
            }

            return sInstance!!
        }
    }
}
