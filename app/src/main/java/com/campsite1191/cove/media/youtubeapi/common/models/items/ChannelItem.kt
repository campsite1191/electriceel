package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

// root element: pivotChannelRenderer
class ChannelItem {
    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.title.simpleText", "$.title.runs[0].text", "$.displayName.runs[0].text")
    private var mTitle: String? = null

    @JsonPath("$.channelId", "$.navigationEndpoint.browseEndpoint.browseId")
    private var mChannelId: String? = null

    @JsonPath("$.videoCountText.runs[0].text")
    private var mVideoCount1: String? = null

    @JsonPath("$.videoCountText.runs[1].text")
    private var mVideoCount2: String? = null

    @JsonPath("$.subscriberCountText.simpleText", "$.subscriberCountText.runs[0].text")
    private var mSubscriberCountText: String? = null

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getTitle(): String? = mTitle

    fun getChannelId(): String? = mChannelId

    fun getVideoCountText(): String? = if (mVideoCount2 != null) "$mVideoCount1$mVideoCount2" else mVideoCount1

    fun getSubscriberCountText(): String? = mSubscriberCountText
}
