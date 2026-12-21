package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class ChannelButton {
    @JsonPath("$.text.simpleText")
    private var mButtonText: String? = null

    @JsonPath("$.navigationEndpoint.browseEndpoint.browseId")
    private var mBrowseId: String? = null

    @JsonPath("$.navigationEndpoint.browseEndpoint.canonicalBaseUrl")
    private var mCanonicalBaseUrl: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null // first video

    @JsonPath("$.navigationEndpoint.watchEndpoint.params")
    private var mParams: String? = null // something like playlistId

    fun getButtonText(): String? = mButtonText

    fun getBrowseId(): String? = mBrowseId

    fun getCanonicalBaseUrl(): String? = mCanonicalBaseUrl

    /**
     * Could be used as a playlistId replacement
     */
    fun getParams(): String? = mParams

    /**
     * First video from the channel uploads
     */
    fun getVideoId(): String? = mVideoId
}
