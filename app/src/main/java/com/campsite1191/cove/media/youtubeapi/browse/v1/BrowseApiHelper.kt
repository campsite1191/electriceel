package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

object BrowseApiHelper {
        fun getHomeQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "default" }

        fun getSubscriptionsQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEsubscriptions" }

        fun getMyLibraryQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEmy_youtube" }

        fun getHistoryQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEhistory" }

        fun getGamingQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEtopics_gaming" }

        fun getNewsQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEtopics_news" }

        fun getNewsQueryUA(): InnertubeRequest = innertubeRequest(AppClient.TV, language = "uk", country = "UA") {
        browseId = "FEtopics_news"
    }

        fun getMusicQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEtopics_music" }

        fun getChannelQuery(channelId: String?): InnertubeRequest = getChannelQuery(channelId, null)

        fun getChannelQuery(channelId: String?, params: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
        browseId = channelId
        this.params = params
    }

    /**
     * Get data param for the next search/grid etc
     * @param nextPageKey [GridTab.getNextPageKey]
     * @return data param
     */
        fun getContinuationQuery(nextPageKey: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
        continuation = nextPageKey
    }

        fun getGuideQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) {}

        fun isGridChannel(channelId: String?): Boolean {
        // return Helpers.equalsAny(channelId, LIKED_MUSIC_BROWSE_ID, SUBSCRIBED_MUSIC_BROWSE_ID, PLAYED_MUSIC_BROWSE_ID)
        // NOTE: user channel starts with 'UC'
        return channelId != null && channelId.startsWith("FE")
    }
}
