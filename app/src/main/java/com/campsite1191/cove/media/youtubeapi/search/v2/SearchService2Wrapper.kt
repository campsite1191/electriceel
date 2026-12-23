package com.campsite1191.cove.media.youtubeapi.search.v2

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.search.SearchTagStorage
import com.campsite1191.cove.media.youtubeapi.search.SearchTagStorage.clear
import com.campsite1191.cove.media.youtubeapi.search.SearchTagStorage.saveTag
import com.campsite1191.cove.util.prefs.GlobalPreferences

internal object SearchService2Wrapper : SearchService2() {
    override fun getSearch(searchText: String?): List<MediaGroup>? {
        saveTagIfNeeded(searchText)

        return super.getSearch(searchText)
    }

    override fun getSearch(searchText: String?, options: Int): List<MediaGroup>? {
        saveTagIfNeeded(searchText)

        return super.getSearch(searchText, options)
    }

    override fun getSearchTags(searchText: String?): List<String>? {
        val result = super.getSearchTags(searchText)

        if (result == null || result.isEmpty()) {
            return getTagsIfNeeded()
        }

        return result
    }

    override fun clearSearchHistory() {
        clear()
    }

    override fun removeTag(tag: String?) {
        SearchTagStorage.removeTag(tag)
        // The account's search history too
        super.removeTag(tag)
    }

    private fun getTagsIfNeeded(): List<String>? {
        if (GlobalPreferencesEntryPoint.isInitialized()) {
            return SearchTagStorage.tags
        }

        return null
    }

    private fun saveTagIfNeeded(searchText: String?) {
        if (GlobalPreferencesEntryPoint.isInitialized()) {
            saveTag(searchText)
        }
    }
}
