package com.campsite1191.cove.media.youtubeapi.search

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import okhttp3.RequestBody

class SearchApiHelper {
    companion object {
        private const val FIRST_SEARCH = "\"query\":\"%s\""
        private const val FIRST_SEARCH_EXT = "\"query\":\"%s\",\"params\":\"%s\""
        private const val CONTINUATION_SEARCH = "\"continuation\":\"%s\""

        @JvmStatic
        fun getSearchQuery(searchText: String?): RequestBody {
            return getSearchQuery(searchText, -1)
        }

        @JvmStatic
        fun getSearchQuery(searchText: String?, options: Int): RequestBody {
            val params = SearchFilterHelper.toParams(options)
            val search = if (params != null) {
                String.format(FIRST_SEARCH_EXT, escape(searchText), params)
            } else {
                String.format(FIRST_SEARCH, escape(searchText))
            }
            return PostDataHelper.createQueryTV(search)
        }

        /**
         * Get data param for the next search
         * @param nextPageKey SearchResult#getNextPageKey()
         * @return data param
         */
        @JvmStatic
        fun getContinuationQuery(nextPageKey: String?): RequestBody {
            val continuation = String.format(CONTINUATION_SEARCH, nextPageKey)
            return PostDataHelper.createQueryTV(continuation)
        }

        private fun escape(text: String?): String {
            return text!!
                .replace("'", "\\'")
                .replace("\"", "\\\"")
        }
    }
}
