package com.campsite1191.cove.media.youtubeapi.search

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

class SearchApiHelper {
    companion object {
                fun getSearchQuery(searchText: String?): InnertubeRequest = getSearchQuery(searchText, -1)

                fun getSearchQuery(searchText: String?, options: Int): InnertubeRequest {
            val params = SearchFilterHelper.toParams(options)
            return innertubeRequest(AppClient.TV) {
                query = searchText
                this.params = params
            }
        }

        /**
         * Get data param for the next search
         * @param nextPageKey SearchResult#getNextPageKey()
         * @return data param
         */
                fun getContinuationQuery(nextPageKey: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
            continuation = nextPageKey
        }
    }
}
