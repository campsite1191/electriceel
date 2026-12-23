package com.campsite1191.cove.media.youtubeapi.search.v1

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.browse.v1.BrowseService
import com.campsite1191.cove.media.youtubeapi.search.SearchApiHelper
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResultContinuation
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchTags
import retrofit2.Call

/**
 * Wraps result from the [SearchApi]
 */
open class SearchService {
    private val mSearchApi: SearchApi = RetrofitHelper.create(SearchApi::class.java)

    open fun getSearch(searchText: String): SearchResult? {
        return getSearch(searchText, -1)
    }

    open fun getSearch(searchText: String, options: Int): SearchResult? {
        val wrapper: Call<SearchResult> =
            mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(searchText, options), getAppService().getVisitorData())
        val searchResult: SearchResult? = RetrofitHelper.get(wrapper)

        if (searchResult == null) {
            Log.e(TAG, String.format("Empty search result for text %s", searchText))
        }

        return searchResult
    }

    /**
     * Method uses results from the [getSearch] call
     * @return video items
     */
    open fun continueSearch(nextSearchPageKey: String?): SearchResultContinuation? {
        if (nextSearchPageKey == null) {
            Log.e(TAG, "Can't get next search page. Next search key is empty.")
            return null
        }

        val wrapper: Call<SearchResultContinuation> =
            mSearchApi.continueSearchResult(SearchApiHelper.getContinuationQuery(nextSearchPageKey))
        val searchResult: SearchResultContinuation? = RetrofitHelper.get(wrapper)

        if (searchResult == null) {
            Log.e(TAG, String.format("Empty next search page result for key %s", nextSearchPageKey))
        }

        return searchResult
    }

    open fun getSearchTags(searchText: String): List<String>? {
        var language: String? = null

        val localeManager = LocaleManager.instance()
        val country: String? = localeManager.getCountry()
        // fix empty popular searches (country and language should match or use only country)
        // language = localeManager.getLanguage();

        return getSearchTags(searchText, null, country, language)
    }

    private fun getSearchTags(searchText: String?, suggestToken: String?, country: String?, language: String?): List<String>? {
        val query = searchText ?: ""

        val wrapper: Call<SearchTags> =
            mSearchApi.getSearchTags(
                query,
                suggestToken,
                country,
                language
            )
        val searchTags: SearchTags? = RetrofitHelper.get(wrapper)

        return searchTags?.getSearchTags()
    }

    open fun clearSearchHistory() {
        // NOP
    }

    open fun removeTag(tag: String?) {
        // NOP
    }

    companion object {
        private val TAG = SearchService::class.java.simpleName

        private fun getAppService(): AppService {
            return AppService.instance()
        }

        private fun getBrowseService(): BrowseService {
            return BrowseService.instance()
        }
    }
}
