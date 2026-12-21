package com.campsite1191.cove.media.youtubeapi.playlist

import android.util.Log
import com.campsite1191.cove.media.googleapi.youtubedata3.YouTubeDataServiceInt
import com.campsite1191.cove.media.googleapi.youtubedata3.impl.ItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.browse.v2.BrowseApiHelper
import com.campsite1191.cove.media.youtubeapi.browse.v2.BrowseService2Wrapper
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemGroupImpl
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemImpl
import com.campsite1191.cove.media.youtubeapi.next.v2.WatchNextService
import com.campsite1191.cove.media.youtubeapi.next.v2.WatchNextServiceWrapper
import com.campsite1191.cove.media.youtubeapi.playlist.impl.YouTubePlaylistInfo
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistFile
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistItemInfo
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs
import java.util.Collections

class PlaylistServiceWrapper private constructor() : PlaylistService(), MediaServicePrefs.ProfileChangeListener {
    private val mRecentEdits: RecentPlaylistEdits = RecentPlaylistEdits()

    init {
        MediaServicePrefs.addListener(this)
    }

    override fun onProfileChanged() {
        // Watch later and Liked videos have the same id for every account
        mRecentEdits.clear()
    }

    /**
     * @return the video was added to the playlist (true) or removed from it (false) in the app, null when it wasn't
     */
    fun getRecentEdit(playlistId: String?, videoId: String?): Boolean? {
        return mRecentEdits.get(playlistId, videoId)
    }

    /**
     * The playlists a video was added to in the app, each with its latest add, a later one greater: YouTube tells about it only a
     * while after it's saved (see PlaylistOrder.sortByEdit)
     */
    val lastAdded: Map<String, Long>
        get() = mRecentEdits.getLastAdded()

    override fun createPlaylist(playlistName: String?, videoId: String?): String? {
        var playlistId: String? = null
        var error: IllegalStateException? = null

        try {
            playlistId = super.createPlaylist(playlistName, videoId)
        } catch (e: IllegalStateException) {
            // Signed out, or YouTube refused it: the playlist stays on this device only
            Log.e(TAG, String.format("Can't create the playlist on YouTube: %s", e.message))
            error = e
        }

        // On YouTube, it's YouTube's only: none is kept here too, a playlist here is another one
        if (playlistId == null) {
            createCachedPlaylist(playlistName, videoId)
        }

        // Signed in, the user expects it on YouTube, so the caller has to say it was kept on this device
        if (error != null && YouTubeSignInService.instance().isSigned()) {
            throw LocalPlaylistException(error)
        }

        return playlistId
    }

    /**
     * A playlist kept on this device only, never sent to YouTube
     */
    fun createLocalPlaylist(playlistName: String) {
        createCachedPlaylist(playlistName, null)
    }

    /**
     * A playlist kept on this device only. Its id comes from its title (see ItemGroupImpl.playlistGroupId), or, made before
     * that, is a number or 12 random characters (an alias of it then), while a YouTube playlist id is longer, e.g. PL and 16 or
     * 32 characters.
     */
    fun copyCachedPlaylist(playlistId: String?) {
        val playlist = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId)

        if (playlist == null) {
            throw IllegalStateException("Playlist not found: $playlistId")
        }

        val videoIds: MutableList<String> = ArrayList()

        for (item in playlist.items) {
            item.videoId?.let { videoIds.add(it) }
        }

        super.createPlaylist(playlist.title, videoIds)
    }

    /**
     * Adds the videos of a playlist kept on this device to a playlist on YouTube, the ones it hasn't yet. Nothing is removed from
     * either, and the one here stays: they're separate playlists still (see copyCachedPlaylist). Merged again, only the videos added
     * here since go.
     * The oldest first (see getMergeOrder): YouTube dates each video with the time it's added, so the newest one here is the newest
     * there too.
     * A video YouTube refuses (e.g. deleted since) doesn't stop the others. Throws when none could be added for that, or when the
     * playlist on YouTube can't be read: its videos tell which ones it has.
     * One merge at a time: another one started meanwhile (e.g. picked again while this one runs) waits, then finds the videos this
     * one added (see getVideosToMerge) instead of adding them twice.
     */
    @Synchronized
    fun mergeCachedPlaylist(playlistId: String?, youTubePlaylistId: String?): PlaylistMergeResult {
        val playlist = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId)

        if (playlist == null) {
            throw IllegalStateException("Playlist not found: $playlistId")
        }

        if (youTubePlaylistId == null || isCachedPlaylist(youTubePlaylistId)) {
            throw IllegalStateException("Not a playlist on YouTube: $youTubePlaylistId")
        }

        // Opened as a channel, all of it (see getPlaylistItems)
        val youTubeVideos = BrowseService2Wrapper.getPlaylistItems("VL$youTubePlaylistId")

        if (youTubeVideos == null) {
            throw IllegalStateException("Can't read the playlist on YouTube: $youTubePlaylistId")
        }

        val items = playlist.items
        val recentEdits: MutableMap<String, Boolean> = HashMap()

        for (item in items) {
            val edit = if (item.videoId != null) mRecentEdits.get(youTubePlaylistId, item.videoId) else null

            if (edit != null) {
                recentEdits[item.videoId!!] = edit
            }
        }

        val videoIds = getVideosToMerge(items, youTubeVideos, recentEdits)
        val existingCount = countVideos(items) - videoIds.size
        val addedVideoIds: MutableList<String> = ArrayList()
        var firstError: RuntimeException? = null

        for (videoId in getMergeOrder(videoIds)) {
            try {
                // Marks the edit, which YouTube tells about only a while after (see getRecentEdit)
                addToPlaylist(youTubePlaylistId, videoId)
                addedVideoIds.add(videoId)
            } catch (e: RuntimeException) {
                Log.e(TAG, String.format("Can't add video %s to playlist %s: %s", videoId, youTubePlaylistId, e.message))

                if (firstError == null) {
                    firstError = e
                }
            }
        }

        if (firstError != null && addedVideoIds.isEmpty()) {
            throw firstError!!
        }

        return PlaylistMergeResult(addedVideoIds, existingCount, videoIds.size - addedVideoIds.size)
    }

    /**
     * The titles of the playlists on YouTube and on this device. A new playlist can't have one: two playlists of one title can't be
     * told apart in the lists, though they're separate playlists.
     */
    fun getPlaylistTitles(): Set<String> {
        val result: MutableSet<String?> = HashSet()

        for (playlist in PlaylistGroupServiceImpl.getPlaylistGroups()) {
            result.add(playlist.title)
        }

        if (YouTubeSignInService.instance().isSigned()) {
            val playlistInfos = super.getPlaylistsInfo(null)

            if (playlistInfos == null) {
                throw IllegalStateException("Can't read the playlists on YouTube")
            }

            for (info in playlistInfos) {
                result.add(info.title)
            }

            // The saved playlists of other channels are in the Playlists section only
            val myPlaylists = BrowseService2Wrapper.getMyPlaylists()

            if (myPlaylists != null && myPlaylists.mediaItems != null) {
                for (playlist in myPlaylists.mediaItems!!) {
                    result.add(playlist?.title)
                }
            }
        }

        result.remove(null)

        return result.filterNotNull().toSet()
    }

    /**
     * The playlists of the Playlists section as a file (see PlaylistFile), videos included
     */
    fun exportPlaylists(playlists: List<MediaItem>): String {
        val result: MutableList<ItemGroup> = ArrayList()

        for (playlist in playlists) {
            val title = playlist.title ?: playlist.channelId ?: ""
            result.add(PlaylistGroupServiceImpl.createPlaylistGroup(title, null, getPlaylistItems(playlist)))
        }

        return PlaylistFile.write(result)
    }

    /**
     * Adds the playlists read from a file (see PlaylistFile) to this device or to YouTube, each a new one: never merged into another
     *
     * @param playlists keyed by the title each is added under, one not taken (see getPlaylistTitles)
     */
    fun importPlaylists(playlists: Map<String, ItemGroup>, toYouTube: Boolean) {
        for ((title, itemGroup) in playlists) {
            val items = addMetadata(itemGroup.items)
            if (toYouTube) {
                val videoIds: MutableList<String> = ArrayList()

                for (item in items) {
                    item.videoId?.let { videoIds.add(it) }
                }

                // YouTube's only: none is kept here too (see createPlaylist)
                super.createPlaylist(title, videoIds)
            } else {
                PlaylistGroupServiceImpl.addPlaylistGroup(PlaylistGroupServiceImpl.createPlaylistGroup(title, null, items))
            }
        }
    }

    override fun getPlaylistsInfo(videoId: String?): List<PlaylistInfo>? {
        val playlistInfos = getCachedPlaylistInfo(super.getPlaylistsInfo(videoId), videoId)
        mRecentEdits.apply(playlistInfos, videoId)

        if (playlistInfos == null) {
            return null
        }

        // The ones kept on this device after YouTube's (see getCachedPlaylistInfo), unless a video was added to them in the app
        return PlaylistOrder.sortByEdit(
            playlistInfos, PlaylistInfo::playlistId, mRecentEdits.getLastAdded(),
            { isWatchLater(it) }, { isLiked(it) }
        )
    }

    /**
     * YouTube's playlists in the order it gives them, then the ones kept on this device in their own (one goes to the top when a video
     * is added to it), separate playlists also when one of each has one title. Ordered later (see getPlaylistsInfo).
     */
    internal fun getCachedPlaylistInfo(playlistsInfos: List<PlaylistInfo>?, videoId: String?): List<PlaylistInfo>? {
        val playlistGroups = PlaylistGroupServiceImpl.getPlaylistGroups()

        if (playlistGroups.isEmpty()) {
            return playlistsInfos
        }

        val result: MutableList<PlaylistInfo> = if (playlistsInfos != null) ArrayList(playlistsInfos) else ArrayList()

        for (itemGroup in playlistGroups) {
            result.add(YouTubePlaylistInfo.from(itemGroup, itemGroup.contains(videoId)))
        }

        return result
    }

    override fun addToPlaylist(playlistId: String?, videoId: String?) {
        val edit = mRecentEdits.put(playlistId, videoId, true)

        try {
            // Kept on this device only: YouTube doesn't know it
            if (!isCachedPlaylist(playlistId)) {
                super.addToPlaylist(playlistId, videoId)
            }
        } catch (e: RuntimeException) {
            mRecentEdits.undo(playlistId, videoId, edit)
            throw e
        }

        addToCachedPlaylist(playlistId, videoId)
    }

    /**
     * To the playlist kept on this device of the id, if it's one. A YouTube playlist gets none kept here: before
     * yuliskov/SmartTube#5728 one with only the videos added in the app took the playlist's place (it seemed to have one video, and
     * shuffle stopped working). Never to a playlist here of the same title: they're separate playlists.
     */
    internal fun addToCachedPlaylist(playlistId: String?, videoId: String?) {
        val playlistGroup = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId) ?: return

        val cachedVideo = PlaylistGroupServiceImpl.cachedItem

        // With its publish date: the age on its card comes from it (see PlaylistItemInfo)
        if (cachedVideo != null && Helpers.equals(cachedVideo.videoId, videoId)) {
            playlistGroup.add(PlaylistItemInfo.withPublishDate(ItemImpl.fromMediaItem(cachedVideo)))
            PlaylistGroupServiceImpl.addPlaylistGroup(playlistGroup) // move to the top
        } else { // Google api quota exceeded
            val ytMetadata = getWatchNextService().getMetadata(videoId!!)
            val title = ytMetadata?.title
            val subtitle = ytMetadata?.secondTitle
            val badgeText = ytMetadata?.badgeText
            val channelId = ytMetadata?.channelId
            val author = ytMetadata?.author
            playlistGroup.add(
                PlaylistItemInfo.withPublishDate(ItemImpl(channelId, title, null, videoId, subtitle, badgeText, -1, -1, author))
            )
            PlaylistGroupServiceImpl.addPlaylistGroup(playlistGroup) // move to the top
        }
    }

    override fun renamePlaylist(playlistId: String?, newName: String?) {
        try {
            super.renamePlaylist(playlistId, newName)
        } catch (e: IllegalStateException) {
            // The server's host follows it (see RetrofitHelper#handleResponseErrors)
            if (Helpers.startsWith(e.message, "ErrorResponse: The caller does not have permission")) {
                throw e
            }
        }

        renameCachedPlaylist(playlistId, newName)
    }

    override fun removePlaylist(playlistId: String) {
        // First remove cached playlists
        PlaylistGroupServiceImpl.removePlaylistGroup(playlistId)

        // NOTE: getPlaylistInfo doesn't contain foreign (imported) playlists. Use browse instead.
        val myPlaylists = BrowseService2Wrapper.getMyPlaylists()
        if (myPlaylists != null &&
            Helpers.containsIf(myPlaylists.mediaItems) { group -> Helpers.equals(group?.playlistId, playlistId) }
        ) {
            super.removePlaylist(playlistId)
        }
    }

    override fun removeFromPlaylist(playlistId: String?, videoId: String?) {
        val edit = mRecentEdits.put(playlistId, videoId, false)

        try {
            // Kept on this device only: YouTube doesn't know it
            if (!isCachedPlaylist(playlistId)) {
                super.removeFromPlaylist(playlistId, videoId)
            }
        } catch (e: RuntimeException) {
            mRecentEdits.undo(playlistId, videoId, edit)
            throw e
        }

        removeFromCachedPlaylist(playlistId, videoId)
    }

    override fun removeWatched(playlistId: String?) {
        try {
            super.removeWatched(playlistId)
        } finally {
            // YouTube picked the videos: one added in the app might be gone. Also after an error: it might have removed them all the same.
            mRecentEdits.forgetAdded(playlistId)
        }
    }

    private fun removeFromCachedPlaylist(playlistId: String?, videoId: String?) {
        val playlistGroup = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId)

        if (playlistGroup != null && videoId != null) {
            playlistGroup.remove(videoId)
        }
    }

    companion object {
        private val TAG = PlaylistServiceWrapper::class.java.simpleName
        private const val LOCAL_PLAYLIST_ID_MAX_LENGTH = 12 // ItemGroupImpl GROUP_ID_LENGTH
        private var sInstance: PlaylistServiceWrapper? = null

        @JvmStatic
        fun instance(): PlaylistServiceWrapper {
            if (sInstance == null) {
                sInstance = PlaylistServiceWrapper()
            }

            return sInstance!!
        }

        private fun createCachedPlaylist(playlistName: String?, videoId: String?) {
            val cachedVideo = PlaylistGroupServiceImpl.cachedItem

            if (videoId == null) {
                val playlist = PlaylistGroupServiceImpl.createPlaylistGroup(playlistName ?: "", null, Collections.emptyList())
                PlaylistGroupServiceImpl.addPlaylistGroup(playlist)
            } else if (cachedVideo != null && Helpers.equals(cachedVideo.videoId, videoId)) {
                val playlist = PlaylistGroupServiceImpl.createPlaylistGroup(
                    playlistName ?: "", cachedVideo.cardImageUrl,
                    Collections.singletonList(PlaylistItemInfo.withPublishDate(ItemImpl.fromMediaItem(cachedVideo)))
                )
                PlaylistGroupServiceImpl.addPlaylistGroup(playlist)
            } else {
                val ytMetadata = getWatchNextService().getMetadata(videoId)
                val title = ytMetadata?.title
                val subtitle = ytMetadata?.secondTitle
                val badgeText = ytMetadata?.badgeText
                val channelId = ytMetadata?.channelId
                val author = ytMetadata?.author
                val playlist = PlaylistGroupServiceImpl.createPlaylistGroup(
                    playlistName ?: "", null,
                    Collections.singletonList(
                        PlaylistItemInfo.withPublishDate(
                            ItemImpl(channelId, title, null, videoId, subtitle, badgeText, -1, -1, author)
                        )
                    )
                )
                PlaylistGroupServiceImpl.addPlaylistGroup(playlist)
            }
        }

        @JvmStatic
        fun isCachedPlaylist(playlistId: String?): Boolean {
            // Watch later and Liked videos are YouTube's, though their ids are short
            return playlistId != null && (playlistId.length <= LOCAL_PLAYLIST_ID_MAX_LENGTH || ItemGroupImpl.isPlaylistTitleId(playlistId)) &&
                    !Helpers.equalsAny(playlistId, BrowseApiHelper.LIKED_PLAYLIST, BrowseApiHelper.WATCH_LATER_PLAYLIST) &&
                    PlaylistGroupServiceImpl.findPlaylistGroup(playlistId) != null
        }

        /**
         * The videos of a playlist kept here that the one on YouTube hasn't, each once, in their order. An edit of the one on YouTube
         * made in the app comes before its videos, which YouTube tells about late (see getRecentEdit): a video added in the app is in
         * it, one removed in the app isn't.
         *
         * @param recentEdits by video id, added (true) or removed (false) in the app
         */
        @JvmStatic
        fun getVideosToMerge(
            items: List<ItemGroup.Item>, youTubeVideos: List<MediaItem?>,
            recentEdits: Map<String, Boolean>
        ): List<String> {
            val skipped: MutableSet<String> = HashSet()

            for (video in youTubeVideos) {
                video?.videoId?.let { skipped.add(it) }
            }

            for ((videoId, isAdded) in recentEdits) {
                if (isAdded) {
                    skipped.add(videoId)
                } else {
                    skipped.remove(videoId)
                }
            }

            val result: MutableList<String> = ArrayList()

            for (item in items) {
                val videoId = item.videoId

                if (videoId != null && skipped.add(videoId)) {
                    result.add(videoId)
                }
            }

            return result
        }

        /**
         * The order to add the videos in: the reverse of the playlist kept here, whose newest is first (see ItemGroupImpl.add).
         * YouTube dates each video with the time it's added: added in the playlist's order, its oldest had the latest date, and a
         * playlist that shows the newest first (e.g. Watch later) put the merged ones on top, the oldest of them first.
         */
        @JvmStatic
        fun getMergeOrder(videoIds: List<String>): List<String> {
            val result: MutableList<String> = ArrayList(videoIds)
            Collections.reverse(result)
            return result
        }

        /**
         * The different videos of the playlist kept here
         */
        private fun countVideos(items: List<ItemGroup.Item>): Int {
            val result: MutableSet<String> = HashSet()

            for (item in items) {
                item.videoId?.let { result.add(it) }
            }

            return result.size
        }

        /**
         * An entry of the Playlists section that is a playlist kept on this device, its videos read from here: the section gives it its
         * id as the channel id (see BrowseService2Wrapper). Else one on YouTube, opened as a channel ("VL" + the playlist id).
         */
        @JvmStatic
        fun isKeptOnDevice(playlist: MediaItem): Boolean {
            return PlaylistGroupServiceImpl.findPlaylistGroup(playlist.channelId) != null
        }

        /**
         * A playlist of the add dialog kept on this device, not one of YouTube's (see getCachedPlaylistInfo)
         */
        @JvmStatic
        fun isKeptOnDevice(playlist: PlaylistInfo): Boolean {
            return playlist is YouTubePlaylistInfo && playlist.isKeptOnDevice()
        }

        /**
         * The videos of a playlist kept on this device, read from here: a row of the Playlists section (see BrowseService2Wrapper)
         */
        @JvmStatic
        fun isKeptOnDevice(playlist: MediaGroup): Boolean {
            return playlist is YouTubeMediaGroup && playlist.isKeptOnDevice
        }

        private fun getPlaylistItems(playlist: MediaItem): List<ItemGroup.Item> {
            // Kept on this device (see isKeptOnDevice)
            val cachedPlaylist = PlaylistGroupServiceImpl.findPlaylistGroup(playlist.channelId)

            if (cachedPlaylist != null) {
                return cachedPlaylist.items
            }

            // On YouTube, opened as a channel ("VL" + the playlist id), all of it
            val channelId = playlist.channelId
            val videos = if (channelId != null && channelId.startsWith("VL")) BrowseService2Wrapper.getPlaylistItems(channelId) else null

            if (videos == null) {
                throw IllegalStateException("Can't read the playlist: " + playlist.title)
            }

            val result: MutableList<ItemGroup.Item> = ArrayList()

            for (video in videos) {
                if (video != null) {
                    result.add(ItemImpl.fromMediaItem(video))
                }
            }

            return result
        }

        /**
         * The title, channel and thumbnail of the videos that have only an id (a list of links)
         */
        private fun addMetadata(items: List<ItemGroup.Item>): List<ItemGroup.Item> {
            val videoIds: MutableList<String> = ArrayList()

            for (item in items) {
                if (item.title == null) {
                    item.videoId?.let { videoIds.add(it) }
                }
            }

            if (videoIds.isEmpty()) {
                return items
            }

            val found: HashMap<String?, ItemGroup.Item> = HashMap()
            // 50 videos a request
            val metadataList: List<ItemMetadata>? = YouTubeDataServiceInt.getVideoMetadata(*videoIds.toTypedArray())

            if (metadataList != null) {
                for (metadata in metadataList) {
                    found[metadata.videoId] = ItemImpl.fromMetadata(metadata)
                }
            }

            val result: MutableList<ItemGroup.Item> = ArrayList()

            for (item in items) {
                var withMetadata: ItemGroup.Item? = if (item.title == null) found[item.videoId] else item

                if (withMetadata == null) { // Google api quota exceeded
                    val ytMetadata = getWatchNextService().getMetadata(item.videoId!!)
                    withMetadata = if (ytMetadata == null) item else ItemImpl(
                        ytMetadata.channelId, ytMetadata.title, null,
                        item.videoId, ytMetadata.secondTitle, ytMetadata.badgeText, -1
                    )
                }

                result.add(withMetadata)
            }

            return result
        }

        private fun isWatchLater(playlistInfo: PlaylistInfo): Boolean {
            return BrowseApiHelper.WATCH_LATER_PLAYLIST == playlistInfo.playlistId
        }

        private fun isLiked(playlistInfo: PlaylistInfo): Boolean {
            return BrowseApiHelper.LIKED_PLAYLIST == playlistInfo.playlistId
        }

        /**
         * The playlists of the add dialog (see getPlaylistsInfo) by title, so that they don't move around, Watch later and Liked videos
         * still on top
         */
        @JvmStatic
        fun sortByTitle(playlistInfos: List<PlaylistInfo>): List<PlaylistInfo> {
            return PlaylistOrder.sort(playlistInfos, { it.title }, { isWatchLater(it) }, { isLiked(it) })
        }

        private fun renameCachedPlaylist(playlistId: String?, newName: String?) {
            if (Helpers.equalsAny(playlistId, BrowseApiHelper.LIKED_PLAYLIST, BrowseApiHelper.WATCH_LATER_PLAYLIST)) {
                throw IllegalStateException("Can't rename a special playlist!")
            }

            val playlistGroup = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId)

            if (playlistGroup != null) {
                PlaylistGroupServiceImpl.renamePlaylistGroup(playlistGroup, newName!!)
            }
        }

        private fun getWatchNextService(): WatchNextService {
            return WatchNextServiceWrapper
        }
    }
}
