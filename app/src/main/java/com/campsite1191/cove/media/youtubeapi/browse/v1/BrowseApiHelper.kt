package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

object BrowseApiHelper {
    @JvmStatic
    fun getHomeQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "default" }

    @JvmStatic
    fun getSubscriptionsQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEsubscriptions" }

    @JvmStatic
    fun getMyLibraryQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEmy_youtube" }

    @JvmStatic
    fun getHistoryQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEhistory" }

    @JvmStatic
    fun getGamingQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEtopics_gaming" }

    @JvmStatic
    fun getNewsQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEtopics_news" }

    @JvmStatic
    fun getNewsQueryUA(): InnertubeRequest = innertubeRequest(AppClient.TV, language = "uk", country = "UA") {
        browseId = "FEtopics_news"
    }

    @JvmStatic
    fun getMusicQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) { browseId = "FEtopics_music" }

    @JvmStatic
    fun getChannelQuery(channelId: String?): InnertubeRequest = getChannelQuery(channelId, null)

    @JvmStatic
    fun getChannelQuery(channelId: String?, params: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
        browseId = channelId
        this.params = params
    }

    /**
     * Get data param for the next search/grid etc
     * @param nextPageKey [GridTab.getNextPageKey]
     * @return data param
     */
    @JvmStatic
    fun getContinuationQuery(nextPageKey: String?): InnertubeRequest = innertubeRequest(AppClient.TV) {
        continuation = nextPageKey
    }

    @JvmStatic
    fun getGuideQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) {}

    @JvmStatic
    fun isGridChannel(channelId: String?): Boolean {
        // return Helpers.equalsAny(channelId, LIKED_MUSIC_BROWSE_ID, SUBSCRIBED_MUSIC_BROWSE_ID, PLAYED_MUSIC_BROWSE_ID)
        // NOTE: user channel starts with 'UC'
        return channelId != null && channelId.startsWith("FE")
    }
}
