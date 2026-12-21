package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class Playlist {
    @JsonPath("$.title")
    private var mTitle: String? = null

    @JsonPath("$.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.currentIndex")
    private var mPlaylistIndex: Int = -1

    @JsonPath("$.totalVideos")
    private var mTotalVideos: Int = 0

    fun getTitle(): String? = mTitle

    fun getPlaylistId(): String? = mPlaylistId

    fun getPlaylistIndex(): Int = mPlaylistIndex

    fun getTotalVideos(): Int = mTotalVideos
}
