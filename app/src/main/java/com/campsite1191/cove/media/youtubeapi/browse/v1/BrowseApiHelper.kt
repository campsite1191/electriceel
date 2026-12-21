package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper

object BrowseApiHelper {
    private const val HOME = "\"browseId\":\"default\""
    private const val GAMING = "\"browseId\":\"FEtopics_gaming\""
    private const val NEWS = "\"browseId\":\"FEtopics_news\""
    private const val SPORTS = "\"browseId\":\"FEtopics_sports\""
    private const val MUSIC = "\"browseId\":\"FEtopics_music\""
    private const val MOVIES = "\"browseId\":\"FEtopics_movies\""
    private const val SUBSCRIPTIONS = "\"browseId\":\"FEsubscriptions\""
    private const val MY_LIBRARY = "\"browseId\":\"FEmy_youtube\""
    private const val HISTORY = "\"browseId\":\"FEhistory\""
    private const val LIKED_MUSIC_BROWSE_ID = "FEmusic_liked_videos"
    private const val SUBSCRIBED_MUSIC_BROWSE_ID = "FEmusic_library_corpus_artists"
    private const val PLAYED_MUSIC_BROWSE_ID = "FEmusic_last_played"
    private const val CONTINUATION = "\"continuation\":\"%s\""
    private const val CHANNEL = "\"browseId\":\"%s\""
    private const val CHANNEL_FULL = "\"browseId\":\"%s\",\"params\":\"%s\""
    //private const val HOME = "\"browseId\":\"FEtopics\""
    //private const val GAMING = "\"browseId\":\"FEtopics\",\"params\":\"-gIGZ2FtaW5n\""
    //private const val NEWS = "\"browseId\":\"FEtopics\",\"params\":\"-gINaGFwcGVuaW5nX25vdw%3D%3D\""
    //private const val MUSIC = "\"browseId\":\"FEtopics\",\"params\":\"-gIFbXVzaWM%3D\""

    @JvmStatic
    fun getHomeQuery(): String {
        return PostDataHelper.createQueryTV(HOME)
    }

    @JvmStatic
    fun getSubscriptionsQuery(): String {
        return PostDataHelper.createQueryTV(SUBSCRIPTIONS)
    }

    @JvmStatic
    fun getMyLibraryQuery(): String {
        return PostDataHelper.createQueryTV(MY_LIBRARY)
    }

    @JvmStatic
    fun getHistoryQuery(): String {
        return PostDataHelper.createQueryTV(HISTORY)
    }

    @JvmStatic
    fun getGamingQuery(): String {
        return PostDataHelper.createQueryTV(GAMING)
    }

    @JvmStatic
    fun getNewsQuery(): String {
        return PostDataHelper.createQueryTV(NEWS)
    }

    @JvmStatic
    fun getNewsQueryUA(): String {
        return PostDataHelper.createQueryTV_UA(NEWS)
    }

    @JvmStatic
    fun getMusicQuery(): String {
        return PostDataHelper.createQueryTV(MUSIC)
    }

    @JvmStatic
    fun getChannelQuery(channelId: String?): String {
        return getChannelQuery(channelId, null)
    }

    @JvmStatic
    fun getChannelQuery(channelId: String?, params: String?): String {
        val channelTemplate = if (params != null) String.format(CHANNEL_FULL, channelId, params) else String.format(CHANNEL, channelId)
        return PostDataHelper.createQueryTV(channelTemplate)
    }

    /**
     * Get data param for the next search/grid etc
     * @param nextPageKey [GridTab.getNextPageKey]
     * @return data param
     */
    @JvmStatic
    fun getContinuationQuery(nextPageKey: String?): String {
        val continuation = String.format(CONTINUATION, nextPageKey)
        return PostDataHelper.createQueryTV(continuation)
    }

    @JvmStatic
    fun getGuideQuery(): String {
        return PostDataHelper.createQueryTV("")
    }

    @JvmStatic
    fun isGridChannel(channelId: String?): Boolean {
        //return Helpers.equalsAny(channelId, LIKED_MUSIC_BROWSE_ID, SUBSCRIBED_MUSIC_BROWSE_ID, PLAYED_MUSIC_BROWSE_ID)
        // NOTE: user channel starts with 'UC'
        return channelId != null && channelId.startsWith("FE")
    }
}
