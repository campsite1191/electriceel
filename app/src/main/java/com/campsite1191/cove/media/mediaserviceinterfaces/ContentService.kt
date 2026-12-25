package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import kotlinx.coroutines.flow.Flow

interface ContentService {
    fun getSearch(searchText: String?): List<MediaGroup>?
    fun getSearch(searchText: String?, options: Int): List<MediaGroup>?
    fun getSearchTags(searchText: String?): List<String>?
    val subscriptionsValue: MediaGroup?

    /**
     * The newest videos and live streams of the channels, newest first (e.g. of a channel group)
     */
    fun getChannelFeed(vararg channelIds: String): MediaGroup?

    /**
     * NOTE: recommended is a part of Home
     */
    val recommended: MediaGroup?
    val history: MediaGroup?

    /**
     * The rows of History on this thread, like My videos: its videos, then its shorts (row kind MediaGroup.ROW_KIND_SHORTS),
     * each continued with its own kind. A row with no video is left out.
     */
    val historyRows: List<MediaGroup>?

    /**
     * The videos of History without its shorts, as a grid: its row of videos (see getHistoryRows) on its own, each page without the shorts
     */
    val historyVideos: MediaGroup?

    /**
     * The signed-in account's Watch later as a grid (MediaGroup.TYPE_WATCH_LATER), unfiltered
     */
    val watchLaterValue: MediaGroup?
    val homeValue: List<MediaGroup>?

    /**
     * The rows of My videos on this thread: the videos, then the shorts (see getMyVideosObserve)
     */
    val myVideos: List<MediaGroup>?
    val subscribedChannels: MediaGroup?
    val subscribedChannelsByNewContent: MediaGroup?
    val subscribedChannelsByName: MediaGroup?
    val subscribedChannelsByLastViewed: MediaGroup?

    /**
     * The subscribed channels by name, each with its channel id (see [.getSubscribedChannelsByName])
     */
    val subscribedChannelsWithIds: MediaGroup?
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
    val subscriptionsObserve: Flow<MediaGroup>

    /**
     * See [.getChannelFeed]
     */
    fun getChannelFeedObserve(vararg channelIds: String): Flow<MediaGroup>

    /**
     * NOTE: recommended is a part of Home
     */
    val recommendedObserve: Flow<MediaGroup>
    val historyObserve: Flow<MediaGroup>

    /**
     * The rows of History (see getHistoryRows), emitted together once both are read
     */
    val historyRowsObserve: Flow<List<MediaGroup>>

    /**
     * See getHistoryVideos
     */
    val historyVideosObserve: Flow<MediaGroup>

    /**
     * The shorts of History, as a grid: its row of shorts (see getHistoryRows) on its own, each page with its shorts only
     */
    val historyShortsObserve: Flow<MediaGroup>
    val watchLaterObserve: Flow<MediaGroup>

    /**
     * The videos of Watch later without its shorts, as a grid, each page without the shorts
     */
    val watchLaterVideosObserve: Flow<MediaGroup>

    /**
     * The shorts of Watch later, as a grid, each page with its shorts only
     */
    val watchLaterShortsObserve: Flow<MediaGroup>
    val homeObserve: Flow<List<MediaGroup>>
    val shortsObserve: Flow<MediaGroup>
    val kidsHomeObserve: Flow<List<MediaGroup>>
    val sportsObserve: Flow<List<MediaGroup>>
    val liveObserve: Flow<List<MediaGroup>>

    /**
     * The rows of My videos (see getMyVideos), emitted together once both are read
     */
    val myVideosObserve: Flow<List<MediaGroup>>

    /**
     * The videos of My videos, as a grid: its row of videos (see getMyVideos) on its own
     */
    val myVideosGridObserve: Flow<MediaGroup>

    /**
     * The shorts of My videos, as a grid: its row of shorts (see getMyVideos) on its own. Nothing when Hide content hides them.
     */
    val myShortsObserve: Flow<MediaGroup>
    val musicObserve: Flow<List<MediaGroup>>
    val newsObserve: Flow<List<MediaGroup>>
    val gamingObserve: Flow<List<MediaGroup>>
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
    val playlistRowsObserve: Flow<List<MediaGroup>>

    /**
     * The Playlists section as rows, in the order of [.getPlaylistsByLastEditedObserve]
     */
    val playlistRowsByLastEditedObserve: Flow<List<MediaGroup>>

    /**
     * The Playlists section: Watch later and Liked videos on top, then by title, so that they don't move around
     */
    val playlistsObserve: Flow<MediaGroup>

    /**
     * The Playlists section as YouTube gives it, the latest edited first, but the ones a video was added to in the app first of all:
     * YouTube tells about it only a while after it's saved. Watch later and Liked videos on top.
     */
    val playlistsByLastEditedObserve: Flow<MediaGroup>

    /**
     * The ids of every video in the signed-in account's Watch later, unfiltered. An error when a page failed.
     */
    val watchLaterVideoIdsObserve: Flow<List<String>>

    /**
     * The ids of the channels the selected account is subscribed to. When they can't be read, or signed out,
     * the ones kept on the device. An error when neither is known.
     */
    val subscribedChannelIdsObserve: Flow<List<String>>

    /**
     * The ids of the channels the signed-in account is a member of, empty for none. An error when they can't be read or signed out.
     */
    val membershipChannelIdsObserve: Flow<List<String>>
    val subscribedChannelsObserve: Flow<MediaGroup>
    val subscribedChannelsByNewContentObserve: Flow<MediaGroup>
    val subscribedChannelsByNameObserve: Flow<MediaGroup>
    val subscribedChannelsByLastViewedObserve: Flow<MediaGroup>
    val subscribedChannelsWithIdsObserve: Flow<MediaGroup>
    fun getGroupObserve(mediaItem: MediaItem?): Flow<MediaGroup>

    /**
     * NOTE: returns unnamed group
     */
    fun getGroupObserve(reloadPageKey: String?): Flow<MediaGroup>
    fun continueGroupObserve(mediaGroup: MediaGroup?): Flow<MediaGroup>
}
