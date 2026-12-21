package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

class NextVideo {
    @JsonPath("$.item.previewButtonRenderer.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.item.previewButtonRenderer.title.simpleText", "$.item.previewButtonRenderer.title.runs[0].text")
    private var mTitle: String? = null

    @JsonPath("$.endpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.endpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null // present only on playlists

    @JsonPath("$.endpoint.watchEndpoint.index")
    private var mPlaylistItemIndex: Int = -1 // index inside a playlist (present only on playlists)

    @JsonPath("$.item.previewButtonRenderer.byline.simpleText", "$.item.previewButtonRenderer.byline.runs[0].text")
    private var mAuthor: String? = null

    @JsonPath("$.endpoint.watchEndpoint.params")
    private var mParams: String? = null

    fun getVideoId(): String? = mVideoId

    fun getTitle(): String? = mTitle

    fun getAuthor(): String? = mAuthor

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getPlaylistId(): String? = mPlaylistId

    fun getPlaylistItemIndex(): Int = mPlaylistItemIndex
}
