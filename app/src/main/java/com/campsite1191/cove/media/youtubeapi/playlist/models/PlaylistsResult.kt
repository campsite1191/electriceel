package com.campsite1191.cove.media.youtubeapi.playlist.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class PlaylistsResult {
    @JsonPath("$.contents[0].addToPlaylistRenderer.playlists[*].playlistAddToOptionRenderer")
    private var mPlaylists: List<PlaylistInfoItem>? = null

    fun getPlaylists(): List<PlaylistInfoItem>? = mPlaylists
}
