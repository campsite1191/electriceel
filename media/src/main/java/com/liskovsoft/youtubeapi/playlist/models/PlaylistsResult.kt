package com.liskovsoft.youtubeapi.playlist.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

class PlaylistsResult {
    @JsonPath("$.contents[0].addToPlaylistRenderer.playlists[*].playlistAddToOptionRenderer")
    private var mPlaylists: List<PlaylistInfoItem>? = null

    fun getPlaylists(): List<PlaylistInfoItem>? = mPlaylists
}
