package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import kotlinx.coroutines.flow.Flow

interface ContentService {
    fun getSearch(searchText: String?): List<MediaGroup>?
    fun getSearch(searchText: String?, options: Int): List<MediaGroup>?
    fun getSearchTags(searchText: String?): List<String>?
    fun getSubscriptions(): MediaGroup?

    /**
     * The newest videos and live streams of the channels, newest first (e.g. of a channel group)
     */
    fun getChannelFeed(vararg channelIds: String): MediaGroup?

    /**
     * NOTE: recommended is a part of Home
     */
    fun getRecommended(): MediaGroup?
    fun getHistory(): MediaGroup?

    /**
     * The rows of History on this thread, like My videos: its videos, then its shorts (row kind MediaGroup.ROW_KIND_SHORTS),
     * each continued with its own kind. A row with no video is left out.
     */
    fun getHistoryRows(): List<MediaGroup>?

    /**
     * The videos of History without its shorts, as a grid: its row of videos (see getHistoryRows) on its own, each page without the shorts
     */
    fun getHistoryVideos(): MediaGroup?

    /**
     * The signed-in account's Watch later as a grid (MediaGroup.TYPE_WATCH_LATER), unfiltered
     */
    fun getWatchLater(): MediaGroup?
    fun getHome(): List<MediaGroup>?

    /**
     * The rows of My videos on this thread: the videos, then the shorts (see getMyVideosObserve)
     */
    fun getMyVideos(): List<MediaGroup>?
    fun getSubscribedChannels(): MediaGroup?
    fun getSubscribedChannelsByNewContent(): MediaGroup?
    fun getSubscribedChannelsByName(): MediaGroup?
    fun getSubscribedChannelsByLastViewed(): MediaGroup?

    /**
     * The subscribed channels by name, each with its channel id (see [.getSubscribedChannelsByName])
     */
    fun getSubscribedChannelsWithIds(): MediaGroup?
    fun getGroup(mediaItem: MediaItem?): MediaGroup?
    fun getChannelSearch(channelId: String?, query: String?): MediaGroup?

    /**
     * NOTE: returns unnamed group
     */
    fun getGroup(reloadPageKey: String?): MediaGroup?
    fun continueGroup(mediaGroup: MediaGroup?): MediaGroup?
    fun enableHistory(enable: Boolean)
    fun clearHistory()
    fun clearSearchHistory()
    fun removeSearchTag(tag: String?)

    // Flow interfaces
    fun getSearchObserve(searchText: String?): Flow<List<MediaGroup>>
    fun getSearchObserve(searchText: String?, options: Int): Flow<List<MediaGroup>>
    fun getSearchTagsObserve(searchText: String?): Flow<List<String>>

    /**
     * The names of the channels a signed-out channel search finds (the first page). Kept out of every search history.
     */
    fun getChannelNamesObserve(query: String?): Flow<List<String>>

    /**
     * The channels a signed-out channel search for the name finds (the first page), each with its name, id and avatar. Kept out of
     * every search history.
     */
    fun getChannelsByNameObserve(name: String?): Flow<List<MediaItem>>
    fun getSubscriptionsObserve(): Flow<MediaGroup>

    /**
     * See [.getChannelFeed]
     */
    fun getChannelFeedObserve(vararg channelIds: String): Flow<MediaGroup>

    /**
     * NOTE: recommended is a part of Home
     */
    fun getRecommendedObserve(): Flow<MediaGroup>
    fun getHistoryObserve(): Flow<MediaGroup>

    /**
     * The rows of History (see getHistoryRows), emitted together once both are read
     */
    fun getHistoryRowsObserve(): Flow<List<MediaGroup>>

    /**
     * See getHistoryVideos
     */
    fun getHistoryVideosObserve(): Flow<MediaGroup>

    /**
     * The shorts of History, as a grid: its row of shorts (see getHistoryRows) on its own, each page with its shorts only
     */
    fun getHistoryShortsObserve(): Flow<MediaGroup>
    fun getWatchLaterObserve(): Flow<MediaGroup>

    /**
     * The videos of Watch later without its shorts, as a grid, each page without the shorts
     */
    fun getWatchLaterVideosObserve(): Flow<MediaGroup>

    /**
     * The shorts of Watch later, as a grid, each page with its shorts only
     */
    fun getWatchLaterShortsObserve(): Flow<MediaGroup>
    fun getHomeObserve(): Flow<List<MediaGroup>>
    fun getShortsObserve(): Flow<MediaGroup>
    fun getKidsHomeObserve(): Flow<List<MediaGroup>>
    fun getSportsObserve(): Flow<List<MediaGroup>>
    fun getLiveObserve(): Flow<List<MediaGroup>>

    /**
     * The rows of My videos (see getMyVideos), emitted together once both are read
     */
    fun getMyVideosObserve(): Flow<List<MediaGroup>>

    /**
     * The videos of My videos, as a grid: its row of videos (see getMyVideos) on its own
     */
    fun getMyVideosGridObserve(): Flow<MediaGroup>

    /**
     * The shorts of My videos, as a grid: its row of shorts (see getMyVideos) on its own. Nothing when Hide content hides them.
     */
    fun getMyShortsObserve(): Flow<MediaGroup>
    fun getMusicObserve(): Flow<List<MediaGroup>>
    fun getNewsObserve(): Flow<List<MediaGroup>>
    fun getGamingObserve(): Flow<List<MediaGroup>>
    fun getChannelObserve(channelId: String?): Flow<List<MediaGroup>>
    fun getChannelObserve(item: MediaItem?): Flow<List<MediaGroup>>
    fun getChannelSortingOptionsObserve(channelId: String?): Flow<List<MediaGroup>>
    fun getChannelSortingOptionsObserve(item: MediaItem?): Flow<List<MediaGroup>>
    fun getChannelSearchObserve(channelId: String?, query: String?): Flow<MediaGroup>

    /**
     * Every video of a playlist, in its order, for a search inside it: YouTube has none, the app matches the videos itself.
     * YouTube's playlist is read page after page, one kept on this device as its cards show it.
     * @param playlistId the playlist's id (not "VL" + it)
     * @return fails, with why and the host, when a page failed: a part of the playlist is never taken for the whole
     */
    fun getPlaylistVideosObserve(playlistId: String?): Flow<MediaGroup>

    /**
     * The page of a playlist with the Videos/Shorts toggle (see the app's ChannelUploadsPresenter), with its shorts that nothing marks
     * marked, as YouTube serves them: its pages tell their shorts as the grids of Watch later do
     */
    fun markShortsObserve(group: MediaGroup?): Flow<MediaGroup>

    /**
     * The Playlists section as rows, Watch later and Liked videos on top, then by title (see [.getPlaylistsObserve])
     */
    fun getPlaylistRowsObserve(): Flow<List<MediaGroup>>

    /**
     * The Playlists section as rows, in the order of [.getPlaylistsByLastEditedObserve]
     */
    fun getPlaylistRowsByLastEditedObserve(): Flow<List<MediaGroup>>

    /**
     * The Playlists section: Watch later and Liked videos on top, then by title, so that they don't move around
     */
    fun getPlaylistsObserve(): Flow<MediaGroup>

    /**
     * The Playlists section as YouTube gives it, the latest edited first, but the ones a video was added to in the app first of all:
     * YouTube tells about it only a while after it's saved. Watch later and Liked videos on top.
     */
    fun getPlaylistsByLastEditedObserve(): Flow<MediaGroup>

    /**
     * The ids of every video in the signed-in account's Watch later, unfiltered. An error when a page failed.
     */
    fun getWatchLaterVideoIdsObserve(): Flow<List<String>>

    /**
     * The ids of the channels the selected account is subscribed to. When they can't be read, or signed out,
     * the ones kept on the device. An error when neither is known.
     */
    fun getSubscribedChannelIdsObserve(): Flow<List<String>>

    /**
     * The ids of the channels the signed-in account is a member of, empty for none. An error when they can't be read or signed out.
     */
    fun getMembershipChannelIdsObserve(): Flow<List<String>>
    fun getSubscribedChannelsObserve(): Flow<MediaGroup>
    fun getSubscribedChannelsByNewContentObserve(): Flow<MediaGroup>
    fun getSubscribedChannelsByNameObserve(): Flow<MediaGroup>
    fun getSubscribedChannelsByLastViewedObserve(): Flow<MediaGroup>
    fun getSubscribedChannelsWithIdsObserve(): Flow<MediaGroup>
    fun getGroupObserve(mediaItem: MediaItem?): Flow<MediaGroup>

    /**
     * NOTE: returns unnamed group
     */
    fun getGroupObserve(reloadPageKey: String?): Flow<MediaGroup>
    fun continueGroupObserve(mediaGroup: MediaGroup?): Flow<MediaGroup>
}
