package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

/**
 * Alt path to get like/subscribe status (when no such info in metadata section, e.g. YouTube Music items)
 */
class ButtonStates {
    @JsonPath("$.subscribeButton.toggleButtonRenderer.isToggled")
    private var mIsSubscribeToggled: Boolean? = null

    @JsonPath("$.likeButton.toggleButtonRenderer.isToggled")
    private var mIsLikeToggled: Boolean? = null

    @JsonPath("$.dislikeButton.toggleButtonRenderer.isToggled")
    private var mIsDislikeToggled: Boolean? = null

    @JsonPath("$.channelButton.videoOwnerRenderer.navigationEndpoint.browseEndpoint.browseId")
    private var mChannelId: String? = null

    @JsonPath("$.channelButton.videoOwnerRenderer.thumbnail.thumbnails[*]")
    private var mChannelThumbnails: List<Thumbnail>? = null

    fun isSubscribeToggled(): Boolean? = mIsSubscribeToggled

    fun isLikeToggled(): Boolean? = mIsLikeToggled

    fun isDislikeToggled(): Boolean? = mIsDislikeToggled

    fun getChannelId(): String? = mChannelId

    fun getChannelThumbnails(): List<Thumbnail>? = mChannelThumbnails
}
