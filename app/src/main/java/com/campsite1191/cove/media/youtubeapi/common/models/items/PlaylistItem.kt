package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

// root element: pivotPlaylistRenderer (e.g. Album)
class PlaylistItem {
    @JsonPath(
        "$.thumbnail.thumbnails[*]",
        "$.thumbnailRenderer.playlistCustomThumbnailRenderer.thumbnail.thumbnails[*]",
        "$.thumbnailRenderer.playlistVideoThumbnailRenderer.thumbnail.thumbnails[*]"
    )
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.title.simpleText", "$.title.runs[0].text")
    private var mTitle: String? = null

    @JsonPath("$.shortBylineText.runs[0].text")
    private var mDescription: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.shortBylineText.runs[0].navigationEndpoint.browseEndpoint.browseId")
    private var mChannelId: String? = null

    @JsonPath("$.playlistId", "$.navigationEndpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.videoCountText.runs[0].text")
    private var mVideoCountText: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.params")
    private var mParams: String? = null

    fun getPlaylistId(): String? = mPlaylistId

    fun getTitle(): String? = mTitle

    fun getVideoId(): String? = mVideoId

    fun getVideoCountText(): String? = mVideoCountText

    fun getDescription(): String? = mDescription

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getChannelId(): String? = mChannelId

    fun getParams(): String? = mParams
}
