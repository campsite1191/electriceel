package com.campsite1191.cove.media.youtubeapi.next

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistItemInfo
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItem
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItemMetadata

internal object WatchNextServiceWrapper : WatchNextService() {
    override fun getMetadata(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): MediaItemMetadata? {
        // The playlists kept on the device are the selected account's: not another's (see YouTubeSignInService.callAs)
        if (!YouTubeSignInService.instance.isSelectedAccountCall) {
            return super.getMetadata(videoId, playlistId, playlistIndex, playlistParams)
        }

        return withCachedPlaylist(super.getMetadata(videoId, playlistId, playlistIndex, playlistParams), videoId, playlistId, playlistIndex)
    }

    /**
     * The playlist kept on this device in place of YouTube's rows when YouTube doesn't tell about it: a playlist kept here only.
     * YouTube's own when it tells about the playlist, though its first row might not be the playlist (seen with big playlists and
     * shuffle). A copy kept here by a YouTube playlist's id, with only the videos added in the app, took that playlist's place
     * before: it seemed to have one video, and shuffle stopped working (yuliskov/SmartTube#5728). No playlist here has a YouTube
     * id now (see PlaylistGroupServiceImpl.separated).
     */
    internal fun withCachedPlaylist(metadata: MediaItemMetadata?, videoId: String?, playlistId: String?, playlistIndex: Int): MediaItemMetadata? {
        if (playlistId == null || (metadata != null && isOfPlaylist(metadata, playlistId))) {
            return metadata
        }

        return transformMetadata(metadata, videoId, playlistId, playlistIndex)
    }

    /**
     * Its first row is the playlist, or it has the playlist's info. Both have the id as it's asked for, e.g. "PL…" or "UU…",
     * without the "VL" of the playlist opened as a channel.
     */
    private fun isOfPlaylist(metadata: MediaItemMetadata, playlistId: String) = metadata.suggestions?.firstOrNull()?.mediaItems?.firstOrNull()?.playlistId == playlistId ||
        metadata.playlistInfo?.playlistId == playlistId

    private fun transformMetadata(metadata: MediaItemMetadata?, videoId: String?, playlistId: String?, playlistIndex: Int) = getCachedGroup(playlistId)?.let { cached ->
        val currentIdx = cached.mediaItems?.indexOfFirst { it?.videoId == videoId }.takeIf { it != -1 } ?: playlistIndex
        val currentItem = cached.mediaItems?.getOrNull(currentIdx)
        YouTubeMediaItemMetadata().apply {
            updateVideoId(currentItem?.videoId)
            updateTitle(currentItem?.title)
            updateSecondTitle(currentItem?.secondTitle)
            val suggestionList = mutableListOf<MediaGroup>()
            suggestionList.add(cached)
            metadata?.suggestions?.let { suggestionList.addAll(it.filterNotNull()) }
            applySuggestions(suggestionList)
            updateNextVideo(cached.mediaItems?.getOrNull(currentIdx + 1))
            updatePlaylistInfo(object : PlaylistInfo {
                override val title: String? get() = cached.title
                override val playlistId: String? get() = playlistId
                override val isSelected: Boolean get() = false
                override val size: Int get() = cached.mediaItems?.size ?: -1
                override val currentIndex: Int get() = currentIdx
            })
        }
    } ?: metadata

    private fun getCachedGroup(playlistId: String?): MediaGroup? {
        val group = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId)
        if (group != null && !group.isEmpty()) {
            // The ages from the dates kept, no lookup: it would hold the video up
            val nowMs = System.currentTimeMillis()

            return YouTubeMediaGroup(MediaGroup.TYPE_SUGGESTIONS).apply {
                updateTitle(group.title)
                updateMediaItems(
                    group.items?.map {
                        YouTubeMediaItem().apply {
                            updateTitle(it.title)
                            updateSecondTitle(PlaylistItemInfo.getSecondTitle(it, null, nowMs))
                            updateCardImageUrl(it.iconUrl)
                            updateVideoId(it.videoId)
                            updateChannelId(it.channelId)
                            updatePlaylistId(playlistId)
                            updateBadgeText(it.badge)
                        }
                    }
                )
            }
        }

        return null
    }
}
