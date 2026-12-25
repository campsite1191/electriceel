package com.campsite1191.cove.media.youtubeapi.playlist.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistInfoItem
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistsResult

class YouTubePlaylistInfo : PlaylistInfo {
    private var titleValue: String? = null
    private var playlistIdValue: String? = null
    private var isSelectedValue: Boolean = false
    private var isKeptOnDeviceValue: Boolean = false

    override val title: String? get() = titleValue

    override val playlistId: String? get() = playlistIdValue

    override val isSelected: Boolean get() = isSelectedValue

    override val size: Int get() = -1

    override val currentIndex: Int get() = -1

    /**
     * A playlist kept on this device, not one of YouTube's list
     */
    fun isKeptOnDevice(): Boolean = isKeptOnDeviceValue

    fun updateSelected(selected: Boolean) {
        isSelectedValue = selected
    }

    companion object {
        fun from(info: PlaylistsResult?): List<PlaylistInfo>? {
            if (info == null) {
                return null
            }

            val result: MutableList<PlaylistInfo> = ArrayList()

            for (playlist in requireNotNull(info.playlistsProp)) {
                result.add(from(playlist))
            }

            return result
        }

        private fun from(playlist: PlaylistInfoItem): YouTubePlaylistInfo {
            val info = YouTubePlaylistInfo()

            info.titleValue = playlist.titleProp
            info.playlistIdValue = playlist.playlistIdProp
            info.isSelectedValue = playlist.isSelected()

            return info
        }

        fun from(itemGroup: ItemGroup, isSelected: Boolean): YouTubePlaylistInfo {
            val info = YouTubePlaylistInfo()

            info.titleValue = itemGroup.title
            info.playlistIdValue = itemGroup.id.toString()
            info.isSelectedValue = isSelected
            info.isKeptOnDeviceValue = true

            return info
        }
    }
}
