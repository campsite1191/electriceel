package com.campsite1191.cove.media.youtubeapi.browse

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.channelfeed.ChannelFeedService
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemGroupImpl
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.BaseMediaGroup
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistOrder
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistServiceWrapper
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistItemInfo
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItem
import java.text.Collator

internal object BrowseServiceWrapper : BrowseService() {
    override val subscriptionsValue: MediaGroup? get() {
        val subscriptions = super.subscriptionsValue

        // The channels kept on the device are the selected account's: not another's (see YouTubeSignInService.callAs)
        if ((subscriptions == null || subscriptions.isEmpty()) && YouTubeSignInService.instance.isSelectedAccountCall) {
            val channelIds = ChannelGroupServiceImpl.subscribedChannelIds

            return channelIds?.let { ChannelFeedService.getFeed(it.toList(), MediaGroup.TYPE_SUBSCRIPTIONS) }
        }

        return subscriptions
    }

    override val subscribedChannelIds: List<String>? get() {
        val channelIds = if (YouTubeSignInService.instance.isSigned()) super.subscribedChannelIds else null

        if (channelIds != null) {
            return channelIds
        }

        // Signed out, all of them are kept on the device. Signed in, the ones seen in the player (see WatchNextService.getMetadata).
        // Only the selected account's (see getSubscriptions).
        return if (YouTubeSignInService.instance.isSelectedAccountCall) {
            ChannelGroupServiceImpl.subscribedChannelIds?.toList() ?: emptyList()
        } else {
            null
        }
    }

    override val subscribedChannels: MediaGroup? get() {
        // Backup channels ones
        // Add each channel on subscribe
        return getCachedChannels(super.subscribedChannels)
    }

    override val subscribedChannelsByName: MediaGroup? get() {
        // Backup channels ones
        // Add each channel on subscribe
        return getCachedChannels(super.subscribedChannelsByName, byName = true)
    }

    override val subscribedChannelsWithIds: MediaGroup? get() {
        // The channels kept on the device have their ids
        return getCachedChannels(super.subscribedChannelsWithIds)
    }

    override val subscribedChannelsByNewContent: MediaGroup? get() {
        // Backup channels ones
        // Add each channel on subscribe
        return getCachedChannels(super.subscribedChannelsByNewContent)
    }

    /**
     * YouTube's channels, or the ones kept on this device when it gives none (e.g. signed out), in the order they were subscribed to,
     * or by name, as YouTube gives its own for Alphabetically
     */
    internal fun getCachedChannels(subscribedChannels: MediaGroup?, byName: Boolean = false): MediaGroup? {
        if (subscribedChannels == null || subscribedChannels.isEmpty()) {
            val channelGroup = ChannelGroupServiceImpl.subscribedChannelGroup

            return if (channelGroup.isEmpty()) {
                null
            } else {
                channelGroup.let {
                    val items = if (byName) {
                        Collator.getInstance().let { collator ->
                            it.items?.sortedWith(Comparator<ItemGroup.Item> { first, second -> collator.compare(first.title ?: "", second.title ?: "") })
                        }
                    } else {
                        it.items
                    }

                    YouTubeMediaGroup(MediaGroup.TYPE_CHANNEL_UPLOADS).apply {
                        updateMediaItems(
                            items?.map {
                                YouTubeMediaItem().apply {
                                    updateTitle(it.title)
                                    updateSecondTitle(it.subtitle)
                                    updateChannelId(it.channelId)
                                    updateCardImageUrl(it.iconUrl)
                                    updateBadgeText(it.badge)
                                }
                            }
                        )
                    }
                }
            }
        }

        // NOTE: Can't backup. ReloadPageKey cannot be used without an account.
        // The channels contain reloadPageKey instead of channelId field.

        return subscribedChannels
    }

    override val myPlaylists: MediaGroup? get() = getCachedPlaylists(super.myPlaylists)

    override val myPlaylistsByLastEdited: MediaGroup? get() = getCachedPlaylists(super.myPlaylistsByLastEdited, byTitle = false)

    /**
     * YouTube's playlists and the ones kept on this device, separate playlists also when one of each has one title. Watch later and
     * Liked videos first, the rest by title, or as YouTube gives them, the ones kept on this device after YouTube's, and the ones a
     * video was added to in the app first of all (see PlaylistOrder).
     */
    internal fun getCachedPlaylists(myPlaylists: MediaGroup?, byTitle: Boolean = true): MediaGroup? {
        val playlistGroups = PlaylistGroupServiceImpl.playlistGroups
        if (playlistGroups.isNotEmpty()) {
            val result: MutableList<MediaItem> = myPlaylists?.mediaItems?.filterNotNull()?.toMutableList() ?: mutableListOf()

            playlistGroups.forEach { group ->
                result.add(
                    YouTubeMediaItem().apply {
                        updateTitle(group.title)
                        updateCardImageUrl(group.items?.firstOrNull()?.iconUrl ?: group.iconUrl)
                        updatePlaylistId(group.id)
                        updateChannelId(group.id)
                        // reloadPageKey = group.getId()
                        updateBadgeText(group.badge ?: "${group.items.size} videos")
                    }
                )
            }

            return YouTubeMediaGroup(myPlaylists?.type ?: MediaGroup.TYPE_USER_PLAYLISTS).apply {
                updateMediaItems(if (byTitle) PlaylistOrder.sort(result) else sortByEdit(result, playlistGroups))
            }
        }

        // YouTube's alone: its first page, the next ones as YouTube gives them (see BaseMediaGroup)
        if (!byTitle && myPlaylists is BaseMediaGroup) {
            myPlaylists.updateMediaItems(sortByEdit(myPlaylists.mediaItems?.filterNotNull().orEmpty(), playlistGroups))
        }

        return myPlaylists
    }

    private fun sortByEdit(playlists: List<MediaItem>, playlistGroups: List<ItemGroup>): List<MediaItem> = PlaylistOrder.sortByEdit(playlists, PlaylistServiceWrapper.instance.lastAdded, playlistGroups.mapTo(HashSet()) { it.id })

    override fun getGroup(reloadPageKey: String, type: Int, title: String?): MediaGroup? = super.getGroup(reloadPageKey, type, title) ?: getCachedGroup(reloadPageKey, type)

    override fun getChannel(channelId: String?, params: String?): Pair<List<MediaGroup?>?, String?>? {
        val channel = super.getChannel(channelId, params) ?: getCachedGroup(channelId, MediaGroup.TYPE_CHANNEL_UPLOADS)?.let { Pair(listOf(it), null) }

        // Signed out, the page is a visitor's, never subscribed: the subscriptions are the channels kept on the device
        // (see ActionsServiceWrapper.subscribe)
        if (channelId != null && !YouTubeSignInService.instance.isSigned()) {
            val isSubscribed = ChannelGroupServiceImpl.subscribedChannelIds?.contains(channelId) == true
            channel?.first?.forEach { (it as? BaseMediaGroup)?.updateChannelSubscribed(isSubscribed) }
        }

        return channel
    }

    override fun getChannelAsGrid(channelId: String?): MediaGroup? = super.getChannelAsGrid(channelId) ?: getCachedGroup(channelId, MediaGroup.TYPE_CHANNEL_UPLOADS)

    /**
     * One kept on this device as its cards show it, without looking its videos up again: opening it did (see getCachedGroup).
     * YouTube's, else a copy kept here of one from before, as getChannel opens it.
     */
    override fun getPlaylistVideos(playlistId: String): MediaGroup? {
        if (PlaylistServiceWrapper.isCachedPlaylist(playlistId)) {
            // An empty one has no group (see getCachedGroup): it has nothing to find, it didn't fail
            return getCachedGroup(playlistId, MediaGroup.TYPE_CHANNEL_UPLOADS, isRefreshed = false)
                ?: YouTubeMediaGroup(MediaGroup.TYPE_CHANNEL_UPLOADS).apply { updateMediaItems(emptyList()) }
        }

        return super.getPlaylistVideos(playlistId) ?: getCachedGroup(playlistId, MediaGroup.TYPE_CHANNEL_UPLOADS, isRefreshed = false)
    }

    /**
     * A playlist kept on this device, by an id YouTube can't open. The entry of a copy of a YouTube playlist from before (e.g. pinned)
     * has its YouTube id: the copy is found by the id of its own now (see PlaylistGroupServiceImpl.separated).
     * @param isRefreshed its videos looked up as they are now (see PlaylistItemInfo.refresh), else as they were kept
     */
    internal fun getCachedGroup(reloadPageKey: String?, type: Int, isRefreshed: Boolean = true): MediaGroup? {
        val group = PlaylistGroupServiceImpl.findPlaylistGroup(reloadPageKey)
            ?: reloadPageKey?.let { PlaylistGroupServiceImpl.findPlaylistGroup(ItemGroupImpl.playlistCopyId(it)) }
        if (group != null && !group.isEmpty()) {
            // The view counts and the ages as they are now, not as they were when the videos were saved
            val details = if (isRefreshed) PlaylistItemInfo.refresh(group) else emptyMap()
            val nowMs = System.currentTimeMillis()

            return YouTubeMediaGroup(type).apply {
                updateTitle(group.title)
                isKeptOnDevice = true
                updateMediaItems(
                    group.items?.map {
                        val itemDetails = it.videoId?.let { id -> details[id] }

                        YouTubeMediaItem().apply {
                            updateTitle(it.title)
                            updateSecondTitle(PlaylistItemInfo.getSecondTitle(it, itemDetails, nowMs))
                            // The channel by itself, not read from the second line: that one may be the text it was saved with
                            // (e.g. "260 views • 2 minutes ago"), without it
                            updateAuthor(PlaylistItemInfo.getAuthor(it, itemDetails))
                            updateCardImageUrl(it.iconUrl)
                            updateVideoId(it.videoId)
                            updateChannelId(it.channelId)
                            // Its id now: an edit of the playlist is kept here (see PlaylistServiceWrapper.isCachedPlaylist)
                            updatePlaylistId(group.id)
                            updateBadgeText(it.badge)
                        }
                    }
                )
            }
        }

        return null
    }
}
