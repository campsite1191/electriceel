package com.liskovsoft.youtubeapi.playlist.impl

import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo
import com.liskovsoft.youtubeapi.playlist.models.PlaylistInfoItem
import com.liskovsoft.youtubeapi.playlist.models.PlaylistsResult

class YouTubePlaylistInfo : PlaylistInfo {
    private var mTitle: String? = null
    private var mPlaylistId: String? = null
    private var mIsSelected: Boolean = false
    private var mIsKeptOnDevice: Boolean = false

    override fun getTitle(): String? = mTitle

    override fun getPlaylistId(): String? = mPlaylistId

    override fun isSelected(): Boolean = mIsSelected

    override fun getSize(): Int = -1

    override fun getCurrentIndex(): Int = -1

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

            info.mTitle = itemGroup.getTitle()
            info.mPlaylistId = itemGroup.getId().toString()
            info.mIsSelected = isSelected
            info.mIsKeptOnDevice = true

            return info
        }
    }
}
