package com.campsite1191.cove.media.youtubeapi.playlist.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistInfoItem
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistsResult

class YouTubePlaylistInfo : PlaylistInfo {
    private var mTitle: String? = null
    private var mPlaylistId: String? = null
    private var mIsSelected: Boolean = false
    private var mIsKeptOnDevice: Boolean = false

    override val title: String? get() = mTitle

    override val playlistId: String? get() = mPlaylistId

    override val isSelected: Boolean get() = mIsSelected

    override val size: Int get() = -1

    override val currentIndex: Int get() = -1

    /**
     * A playlist kept on this device, not one of YouTube's list
     */
    fun isKeptOnDevice(): Boolean = mIsKeptOnDevice

    fun setSelected(selected: Boolean) {
        mIsSelected = selected
    }

    companion object {
        @JvmStatic
        fun from(info: PlaylistsResult?): List<PlaylistInfo>? {
            if (info == null) {
                return null
            }

            val result: MutableList<PlaylistInfo> = ArrayList()

            for (playlist in info.getPlaylists()!!) {
                result.add(from(playlist))
            }

            return result
        }

        private fun from(playlist: PlaylistInfoItem): YouTubePlaylistInfo {
            val info = YouTubePlaylistInfo()

            info.mTitle = playlist.getTitle()
            info.mPlaylistId = playlist.getPlaylistId()
            info.mIsSelected = playlist.isSelected()

            return info
        }

        @JvmStatic
        fun from(itemGroup: ItemGroup, isSelected: Boolean): YouTubePlaylistInfo {
            val info = YouTubePlaylistInfo()

            info.mTitle = itemGroup.title
            info.mPlaylistId = itemGroup.id.toString()
            info.mIsSelected = isSelected
            info.mIsKeptOnDevice = true

            return info
        }
    }
}
