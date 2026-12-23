package com.campsite1191.cove.media.youtubeapi.browse.v2

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubePlayerRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

internal object BrowseApiHelper {
    const val WATCH_LATER_CHANNEL_ID = "VLWL"
    const val LIKED_CHANNEL_ID = "VLLL"
    const val FAVORITES_CHANNEL_ID = "VLFL" // NOTE: it's only the beginning part
    const val WATCH_LATER_PLAYLIST = "WL"
    const val LIKED_PLAYLIST = "LL"

    private const val HOME_TV_ID = "default"
    private const val HYPE_ID = "FEhype_leaderboard"

    private const val CHANNEL_HOME_PARAMS = "EghmZWF0dXJlZPIGBAoCMgA%3D"
    private const val CHANNEL_VIDEOS_PARAMS = "EgZ2aWRlb3PyBgQKAjoA"
    private const val CHANNEL_SHORTS_PARAMS = "EgZzaG9ydHPyBgUKA5oBAA%3D%3D"
    private const val CHANNEL_LIVE_PARAMS = "EgdzdHJlYW1z8gYECgJ6AA%3D%3D"
    private const val CHANNEL_PLAYLISTS_PARAMS = "EglwbGF5bGlzdHPyBgQKAkIA"
    private const val CHANNEL_RELEASES_PARAMS = "EghyZWxlYXNlc_IGBQoDsgEA"
    private const val CHANNEL_COMMUNITY_PARAMS = "Egljb21tdW5pdHnyBgQKAkoA"
    private const val CHANNEL_SEARCH_PARAMS = "EgZzZWFyY2jyBgQKAloA"
    private const val LIKED_MUSIC_CONTINUATION = "4qmFsgIWEhRGRW11c2ljX2xpa2VkX3ZpZGVvcw%3D%3D"
    private const val MY_WATCH_LATER_PARAMS = "cAc%3D"
    private const val REEL_PARAMS = "CA8%3D"

    fun getHomeQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = HOME_TV_ID }

    fun getHypeQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = HYPE_ID }

    fun getChannelQuery(client: AppClient, channelId: String, params: String? = null): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        this.params = params
    }

    fun getChannelHomeQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_HOME_PARAMS
    }

    fun getChannelVideosQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_VIDEOS_PARAMS
    }

    fun getChannelShortsQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_SHORTS_PARAMS
    }

    fun getChannelLiveQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_LIVE_PARAMS
    }

    fun getChannelPlaylistsQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_PLAYLISTS_PARAMS
    }

    fun getChannelReleasesQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_RELEASES_PARAMS
    }

    fun getChannelCommunityQuery(client: AppClient, channelId: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_COMMUNITY_PARAMS
    }

    fun getChannelSearchQuery(client: AppClient, channelId: String, query: String): InnertubeRequest = innertubeRequest(client) {
        browseId = channelId
        params = CHANNEL_SEARCH_PARAMS
        this.query = query
    }

    fun getKidsHomeQuery(): InnertubeRequest = innertubeRequest(AppClient.TV_KIDS) { browseId = "FEkids_home" }

    fun getKidsHomeQuery(params: String): InnertubeRequest = innertubeRequest(AppClient.TV_KIDS) {
        browseId = "FEkids_home"
        this.params = params
    }

    fun getReelQuery(): InnertubeRequest = innertubeRequest(AppClient.WEB) {
        disablePlayerResponse = true
        inputType = "REEL_WATCH_INPUT_TYPE_SEEDLESS"
        params = REEL_PARAMS
    }

    fun getMusicQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEtopics_music" }

    fun getLikedMusicQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "VLLM" }

    fun getLikedMusicContinuation(client: AppClient): InnertubeRequest = getContinuationQuery(client, LIKED_MUSIC_CONTINUATION)

    fun getNewMusicAlbumsQuery(): InnertubeRequest = innertubeRequest(AppClient.WEB_MUSIC) {
        browseId = "FEmusic_new_releases_albums"
    }

    fun getNewMusicVideosQuery(): InnertubeRequest = innertubeRequest(AppClient.WEB_MUSIC) {
        browseId = "FEmusic_new_releases_videos"
    }

    fun getNewsQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEtopics_news" }

    fun getGamingQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEtopics_gaming" }

    fun getMyLibraryQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FElibrary" }

    fun getMyHistoryQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEhistory" }

    fun getMyWatchLaterQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) {
        browseId = "FEmy_youtube"
        params = MY_WATCH_LATER_PARAMS
    }

    fun getReelDetailsQuery(client: AppClient, videoId: String, params: String): InnertubeRequest = innertubeRequest(client) {
        disablePlayerResponse = true
        this.params = params
        playerRequest = InnertubePlayerRequest(videoId = videoId)
    }

    fun getReelContinuationQuery(client: AppClient, sequenceParams: String): InnertubeRequest = innertubeRequest(client) {
        this.sequenceParams = sequenceParams
    }

    fun getReelContinuation2Query(client: AppClient, nextPageKey: String): InnertubeRequest = innertubeRequest(client) {
        continuation = nextPageKey
    }

    fun getSubscriptionsQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEsubscriptions" }

    /**
     * The left nav of the TV app (see GuideResult.getMembershipChannelIds)
     */
    fun getGuideQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) {}

    fun getSportsQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEtopics_sports" }

    fun getLiveQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEtopics_live" }

    fun getMyVideosQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEmy_videos" }

    fun getMoviesQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEtopics_movies" }

    /**
     * Get data param for the next search/grid etc
     * @param nextPageKey [GridTab.getNextPageKey]
     * @return data param
     */
    fun getContinuationQuery(client: AppClient, nextPageKey: String): InnertubeRequest = innertubeRequest(client) {
        continuation = nextPageKey
    }

    fun getMyPlaylistQuery(client: AppClient): InnertubeRequest = innertubeRequest(client) { browseId = "FEplaylist_aggregation" }
}
