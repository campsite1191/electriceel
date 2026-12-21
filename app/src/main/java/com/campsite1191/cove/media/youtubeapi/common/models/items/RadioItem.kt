package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

// root element: pivotRadioRenderer (e.g. YouTube Mix)
class RadioItem {
    @JsonPath("$.playlistId", "$.navigationEndpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.title.runs[0].text", "$.title.simpleText")
    private var mTitle: String? = null

    @JsonPath("$.secondaryNavigationEndpoint.watchEndpoint.videoId")
    private var mSecondVideoId: String? = null

    @JsonPath("$.videoCountText.runs[0].text")
    private var mVideoCountText: String? = null

    @JsonPath("$.videoCountShortText.runs[0].text")
    private var mVideoCountShortText: String? = null

    @JsonPath("$.longBylineText.simpleText")
    private var mDescription: String? = null

    @JsonPath("$.thumbnailText.runs[0].text")
    private var mThumbnailText1: String? = null

    @JsonPath("$.thumbnailText.runs[1].text")
    private var mThumbnailText2: String? = null

    @JsonPath("$.thumbnailRenderer.playlistVideoThumbnailRenderer.thumbnail.thumbnails[*]", "$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.params")
    private var mParams: String? = null

    fun getPlaylistId(): String? = mPlaylistId

    fun getTitle(): String? = mTitle

    fun getVideoId(): String? = mVideoId

    fun getSecondVideoId(): String? = mSecondVideoId

    fun getVideoCountText(): String? = mVideoCountText

    fun getVideoCountShortText(): String? = mVideoCountShortText

    fun getDescription(): String? = mDescription

    fun getThumbnailText(): String = "$mThumbnailText1 $mThumbnailText2"

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getParams(): String? = mParams
}
