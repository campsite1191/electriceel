package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

class MusicItem {
    @JsonPath("$.navigationEndpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.index")
    private var mPlaylistIndex: Int = -1

    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.primaryText.simpleText", "$.primaryText.runs[0].text")
    private var mTitle: String? = null

    @JsonPath("$.secondaryText.simpleText", "$.secondaryText.runs[0].text")
    private var mUserName: String? = null

    @JsonPath("$.tertiaryText.simpleText")
    private var mViewsAndPublished: String? = null

    @JsonPath("$.tertiaryText.runs[0].text")
    private var mViewCountText: String? = null

    @JsonPath("$.tertiaryText.runs[2].text")
    private var mPublishedText: String? = null

    @JsonPath("$.lengthText.simpleText", "$.lengthText.runs[0].text")
    private var mLengthText: String? = null

    @JsonPath("$.lengthText.accessibility.accessibilityData.label")
    private var mAccessibilityLength: String? = null

    @JsonPath("$.menu.menuRenderer.items[0].menuNavigationItemRenderer.navigationEndpoint.browseEndpoint.browseId")
    private var mChannelId: String? = null

    @JsonPath("$.thumbnailOverlays[0].thumbnailOverlayResumePlaybackRenderer.percentDurationWatched")
    private var mPercentWatched: Int = 0

    @JsonPath("$.richThumbnail.movingThumbnailRenderer.movingThumbnailDetails.thumbnails[0].url")
    private var mRichThumbnailUrl: String? = null

    fun getVideoId(): String? = mVideoId

    fun getPlaylistId(): String? = mPlaylistId

    fun getPlaylistIndex(): Int = mPlaylistIndex

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getTitle(): String? = mTitle

    fun getUserName(): String? = mUserName

    fun getViewsAndPublished(): String? = mViewsAndPublished

    fun getViewCountText(): String? {
        if (mViewCountText != null) {
            return mViewCountText
        }

        val viewsAndPublished = mViewsAndPublished ?: return null

        if (!viewsAndPublished.contains(YouTubeHelper.TEXT_DELIM)) {
            return null
        }

        return viewsAndPublished.split(YouTubeHelper.TEXT_DELIM.toRegex())[0]
    }

    fun getPublishedText(): String? {
        if (mPublishedText != null) {
            return mPublishedText
        }

        val viewsAndPublished = mViewsAndPublished ?: return null

        if (!viewsAndPublished.contains(YouTubeHelper.TEXT_DELIM)) {
            return null
        }

        return viewsAndPublished.split(YouTubeHelper.TEXT_DELIM.toRegex())[1]
    }

    fun getLengthText(): String? = mLengthText

    fun getAccessibilityLength(): String? = mAccessibilityLength

    fun getChannelId(): String? = mChannelId

    fun getPercentWatched(): Int = mPercentWatched

    fun getRichThumbnailUrl(): String? = mRichThumbnailUrl
}
