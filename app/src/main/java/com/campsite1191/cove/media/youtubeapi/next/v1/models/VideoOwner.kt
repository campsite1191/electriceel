package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

class VideoOwner {
    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.title.simpleText", "$.title.runs[0].text")
    private var mVideoAuthor: String? = null

    @JsonPath("$.subscriptionButton.subscribed", "$.subscribed", "$.subscribeButton.subscribeButtonRenderer.subscribed")
    private var mIsSubscribed: Boolean? = null

    @JsonPath("$.navigationEndpoint.browseEndpoint.browseId", "$.subscribeButton.subscribeButtonRenderer.channelId")
    private var mChannelId: String? = null

    @JsonPath(
        "$.subscriberCountText.simpleText", "$.subscriberCountText.runs[0].text",
        "$.subscribeButton.subscribeButtonRenderer.subscriberCountText.runs[0].text"
    )
    private var mSubscriberCount: String? = null

    @JsonPath(
        "$.longSubscriberCountText.runs[0].text",
        "$.subscribeButton.subscribeButtonRenderer.longSubscriberCountText.runs[0].text"
    )
    private var mSubscriberCountLong: String? = null

    @JsonPath(
        "$.shortSubscriberCountText.runs[0].text",
        "$.subscribeButton.subscribeButtonRenderer.shortSubscriberCountText.runs[0].text"
    )
    private var mSubscriberCountShort: String? = null

    @JsonPath("$.badges[*].metadataBadgeRenderer.icon.iconType")
    private var mBadgeIconTypes: List<String>? = null

    @JsonPath("$.badges[*].metadataBadgeRenderer.style")
    private var mBadgeStyles: List<String>? = null

    fun getVideoAuthor(): String? = mVideoAuthor

    fun isSubscribed(): Boolean? = mIsSubscribed

    fun getChannelId(): String? = mChannelId

    fun getSubscriberCount(): String? = mSubscriberCount

    fun getSubscriberCountLong(): String? = mSubscriberCountLong

    fun getSubscriberCountShort(): String? = mSubscriberCountShort

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    /**
     * The channel has YouTube's verified badge (the check after its name): its owner badge is the check icon, or says it
     * is the verified one (the icon alone isn't translated, the style may be missing).
     */
    fun isVerified(): Boolean {
        if (mBadgeIconTypes != null && mBadgeIconTypes!!.contains(BADGE_ICON_VERIFIED)) {
            return true
        }

        return mBadgeStyles != null && mBadgeStyles!!.contains(BADGE_STYLE_VERIFIED)
    }

    companion object {
        const val BADGE_ICON_VERIFIED = "CHECK_CIRCLE_THICK"
        const val BADGE_STYLE_VERIFIED = "BADGE_STYLE_TYPE_VERIFIED"
    }
}
