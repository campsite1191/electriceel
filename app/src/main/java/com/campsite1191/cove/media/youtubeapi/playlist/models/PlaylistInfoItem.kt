package com.campsite1191.cove.media.youtubeapi.playlist.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class PlaylistInfoItem {
    companion object {
        private const val CONTAINS_SELECTED_NONE = "NONE"
        private const val CONTAINS_SELECTED_ALL = "ALL"
    }

    @JsonPath("$.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.title.simpleText")
    private var mTitle: String? = null

    @JsonPath("$.containsSelectedVideos")
    private var mContainsSelected: String? = null

    fun getPlaylistId(): String? = mPlaylistId

    fun getTitle(): String? = mTitle

    fun getContainsSelected(): String? = mContainsSelected

    fun isSelected(): Boolean = CONTAINS_SELECTED_ALL == mContainsSelected
}
