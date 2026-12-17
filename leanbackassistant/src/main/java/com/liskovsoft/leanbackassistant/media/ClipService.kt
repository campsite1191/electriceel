package com.liskovsoft.leanbackassistant.media

import android.annotation.SuppressLint
import android.content.Context
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper
import com.liskovsoft.leanbackassistant.R
import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import java.util.concurrent.Callable

@SuppressLint("StaticFieldLeak")
class ClipService(private val context: Context) {
    val subscriptionsPlaylist: Playlist
        get() = getSubscriptionsPlaylist(null)

    val historyPlaylist: Playlist
        get() = getHistoryPlaylist(null)

    val recommendedPlaylist: Playlist
        get() = getRecommendedPlaylist(null)

    /**
     * @return null when the app hasn't said yet (see setChannelsSource): the channels are left as they are
     */
    val accountChannels: List<AccountChannels>?
        get() {
            val source = sChannelsSource
            return source?.getAccountChannels()
        }

    /**
     * The ones the account shows: the app's own it chose, then the playlists it added, each a channel of its own.
     * Their ids start with the account's: the channels of each account are its own.
     */
    fun getChannels(account: AccountChannels): List<Playlist> {
        val result = ArrayList<Playlist>()

        if (account.isChannelEnabled(SUBSCRIPTIONS_PROVIDER_ID)) {
            result.add(getSubscriptionsPlaylist(account))
        }

        if (account.isChannelEnabled(RECOMMENDED_PROVIDER_ID)) {
            result.add(getRecommendedPlaylist(account))
        }

        if (account.isChannelEnabled(HISTORY_PROVIDER_ID)) {
            result.add(getHistoryPlaylist(account))
        }

        if (account.isChannelEnabled(MY_VIDEOS_PROVIDER_ID)) {
            result.add(getMyVideosPlaylist(account))
        }

        if (account.isChannelEnabled(MY_SHORTS_PROVIDER_ID)) {
            result.add(getMyShortsPlaylist(account))
        }

        for ((playlistId, title) in account.playlists) {
            result.add(createUserPlaylist(account, playlistId, title))
        }

        return result
    }

    /**
     * Its channels get their videos in it: the account's, whichever is selected (see SignInService.callAs)
     */
    @Throws(Exception::class)
    fun <T> call(account: AccountChannels, callable: Callable<T>): T {
        return YouTubeServiceManager.instance().signInService.callAs(account.account, callable)
    }

    private fun getSubscriptionsPlaylist(account: AccountChannels?): Playlist {
        return createPlaylist(
            account,
            R.string.header_subscriptions,
            SUBSCRIPTIONS_ID,
            SUBS_CHANNEL_ID,
            SUBS_PROGRAMS_IDS,
            SUBSCRIPTIONS_URL,
            R.drawable.generic_channels,
            ContentService::getSubscriptions,
            false
        )
    }

    private fun getHistoryPlaylist(account: AccountChannels?): Playlist {
        return createPlaylist(
            account,
            R.string.header_history,
            HISTORY_ID,
            HISTORY_CHANNEL_ID,
            HISTORY_PROGRAMS_IDS,
            HISTORY_URL,
            R.drawable.generic_channels,
            ContentService::getHistory,
            false
        )
    }

    private fun getRecommendedPlaylist(account: AccountChannels?): Playlist {
        return createPlaylist(
            account,
            R.string.recommended,
            RECOMMENDED_ID,
            RECOMMENDED_CHANNEL_ID,
            RECOMMENDED_PROGRAMS_IDS,
            RECOMMENDED_URL,
            R.drawable.generic_channels,
            ContentService::getRecommended,
            true
        )
    }

    /**
     * The videos of the account, its first row of My videos
     */
    private fun getMyVideosPlaylist(account: AccountChannels): Playlist {
        return createPlaylist(
            account,
            R.string.my_videos,
            MY_VIDEOS_ID,
            MY_VIDEOS_CHANNEL_ID,
            MY_VIDEOS_PROGRAMS_IDS,
            MY_VIDEOS_URL,
            R.drawable.generic_channels,
            GroupCallback { contentService -> getMyVideosGroup(contentService, 0) },
            false
        )
    }

    /**
     * The shorts of the account, its second row of My videos
     */
    private fun getMyShortsPlaylist(account: AccountChannels): Playlist {
        return createPlaylist(
            account,
            R.string.my_videos_shorts,
            MY_SHORTS_ID,
            MY_SHORTS_CHANNEL_ID,
            MY_SHORTS_PROGRAMS_IDS,
            MY_VIDEOS_URL,
            R.drawable.generic_channels,
            GroupCallback { contentService -> getMyVideosGroup(contentService, 1) },
            false
        )
    }

    private fun createUserPlaylist(account: AccountChannels, playlistId: String, title: String): Playlist {
        val providerId = createProviderId(account, USER_PLAYLIST_ID_PREFIX + playlistId)
        val playlist = Playlist(
            createChannelTitle(account, title),
            providerId,
            GroupCallback { getPlaylistGroup(playlistId) }
        )
        playlist.channelKey = providerId
        playlist.programsKey = providerId
        playlist.playlistUrl = PLAYLIST_URL + playlistId
        playlist.logoResId = R.drawable.generic_channels

        return playlist
    }

    private fun createPlaylist(
        account: AccountChannels?,
        titleResId: Int,
        id: Int,
        channelId: String,
        programId: String,
        recommendedUrl: String,
        logoResId: Int,
        callback: GroupCallback,
        isDefault: Boolean
    ): Playlist {
        var title: String = context.resources.getString(titleResId)
        var providerId = id.toString()
        var channelKey = channelId
        var programsKey = programId

        if (account != null) {
            title = createChannelTitle(account, title)
            providerId = createProviderId(account, providerId)
            // Each account's channel is its own
            channelKey = providerId
            programsKey = providerId
        }

        val playlist = Playlist(title, providerId, callback, isDefault)
        playlist.channelKey = channelKey
        playlist.programsKey = programsKey
        playlist.playlistUrl = recommendedUrl
        playlist.logoResId = logoResId

        return playlist
    }

    /**
     * What the app knows of the accounts: the channels each chose to show
     */
    fun interface ChannelsSource {
        /**
         * @return the channels of each account, and of the user signed out. Null: the accounts can't be read yet.
         */
        fun getAccountChannels(): List<AccountChannels>?
    }

    fun interface GroupCallback {
        fun call(mediaTabManager: ContentService): MediaGroup?
    }

    companion object {
        /**
         * After the account's id, the start of the provider id of the channel of a playlist the account added (see getChannels):
         * the rest is the playlist id
         */
        private const val USER_PLAYLIST_ID_PREFIX = "playlist_"
        /**
         * Between the account's id and the channel's in the provider id of each channel (see AccountChannels.getId)
         */
        private const val PROVIDER_ID_DELIM = "/"
        private const val CHANNEL_TITLE_DELIM = " - "
        private const val SUBSCRIPTIONS_ID = 1
        private const val HISTORY_ID = 2
        private const val RECOMMENDED_ID = 3
        private const val MY_VIDEOS_ID = 4
        private const val MY_SHORTS_ID = 5

        /**
         * The app's own channels: each account chooses which it shows (see AccountChannels.isChannelEnabled)
         */
        @JvmField
        val SUBSCRIPTIONS_PROVIDER_ID: String = Integer.toString(SUBSCRIPTIONS_ID)

        @JvmField
        val HISTORY_PROVIDER_ID: String = Integer.toString(HISTORY_ID)

        @JvmField
        val RECOMMENDED_PROVIDER_ID: String = Integer.toString(RECOMMENDED_ID)

        @JvmField
        val MY_VIDEOS_PROVIDER_ID: String = Integer.toString(MY_VIDEOS_ID)

        @JvmField
        val MY_SHORTS_PROVIDER_ID: String = Integer.toString(MY_SHORTS_ID)

        private const val MY_VIDEOS_CHANNEL_ID = "my_videos_channel_id"
        private const val MY_VIDEOS_PROGRAMS_IDS = "my_videos_programs_ids"
        private const val MY_SHORTS_CHANNEL_ID = "my_shorts_channel_id"
        private const val MY_SHORTS_PROGRAMS_IDS = "my_shorts_programs_ids"
        private const val SUBS_CHANNEL_ID = "subs_channel_id"
        private const val SUBS_PROGRAMS_IDS = "subs_clips_ids"
        private const val RECOMMENDED_CHANNEL_ID = "recommended_channel_id"
        private const val RECOMMENDED_PROGRAMS_IDS = "recommended_programs_ids"
        private const val HISTORY_CHANNEL_ID = "history_channel_id"
        private const val HISTORY_PROGRAMS_IDS = "history_programs_ids"
        private const val SUBSCRIPTIONS_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEsubscriptions&resume"
        private const val HISTORY_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEmy_youtube&resume"
        private const val RECOMMENDED_URL = "https://www.youtube.com/tv#/zylon-surface?c=default&resume"
        private const val MY_VIDEOS_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEmy_videos&resume"
        private const val PLAYLIST_URL = "https://www.youtube.com/playlist?list="

        @SuppressLint("StaticFieldLeak")
        private var mInstance: ClipService? = null
        private var sChannelsSource: ChannelsSource? = null

        @JvmStatic
        fun instance(context: Context): ClipService {
            val current = mInstance
            if (current != null) {
                return current
            }

            val created = ClipService(context.applicationContext)
            mInstance = created
            return created
        }

        /**
         * Set by the app when it starts: the channels can be updated before anything else of the app runs
         */
        @JvmStatic
        fun setChannelsSource(source: ChannelsSource?) {
            sChannelsSource = source
        }

        /**
         * Read on this thread, the thread of the account's call (see call): the videos, then the shorts, found from the channel
         * of the videos (none without them)
         */
        private fun getMyVideosGroup(contentService: ContentService, index: Int): MediaGroup? {
            val rows = contentService.myVideos

            return if (rows != null && rows.size > index) rows[index] else null
        }

        private fun createProviderId(account: AccountChannels, channelId: String): String {
            return account.id + PROVIDER_ID_DELIM + channelId
        }

        /**
         * "Account name - Title": the launcher shows whose content a channel is. Signed out, the title alone.
         */
        private fun createChannelTitle(account: AccountChannels, title: String): String {
            val accountName = account.name

            return if (!accountName.isNullOrEmpty()) accountName + CHANNEL_TITLE_DELIM + title else title
        }

        /**
         * The videos of the playlist, loaded the way the app opens it (YouTube's or one kept on the device)
         * @return null when it can't be loaded, so the channel keeps the videos it has
         */
        private fun getPlaylistGroup(playlistId: String): MediaGroup? {
            val metadata: MediaItemMetadata? = YouTubeServiceManager.instance().mediaItemService.getMetadata(null, playlistId, 0, null)
            val suggestions = metadata?.suggestions

            if (suggestions == null) {
                return null
            }

            // Not a row of related videos: the playlist's own
            return Helpers.findFirst(suggestions) { group ->
                val mediaItems = group?.mediaItems
                val firstItem = if (mediaItems != null) Helpers.findFirst(mediaItems) { item -> item != null } else null
                firstItem != null && Helpers.equals(firstItem.playlistId, playlistId)
            }
        }
    }
}
