package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.media.youtubeapi.common.models.V2.MetadataBadge

/**
 * Root element: gridVideoRenderer/pivotVideoRenderer
 */
class VideoItem {
    @JsonPath("$.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.index")
    private var mPlaylistIndex: Int = -1

    @JsonPath("$.navigationEndpoint.clickTrackingParams")
    private var mClickTrackingParams: String? = null

    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.channelThumbnail.thumbnails[0]")
    private var mChannelThumbnail: String? = null

    @JsonPath("$.title")
    private var mTitle: TextItem? = null

    @JsonPath("$.shortBylineText", "$.shortBylineText", "$.longBylineText")
    private var mUserName: TextItem? = null

    @JsonPath(
        "$.shortBylineText.runs[0].navigationEndpoint.browseEndpoint.browseId",
        "$.longBylineText.runs[0].navigationEndpoint.browseEndpoint.browseId"
    )
    private var mChannelId: String? = null

    @JsonPath("$.menu.menuRenderer.items[*].menuNavigationItemRenderer.navigationEndpoint.browseEndpoint.browseId")
    private var mMenuChannelId: List<String>? = null

    @JsonPath("$.menu.menuRenderer.items[*].menuServiceItemRenderer.serviceEndpoint.feedbackEndpoint.feedbackToken")
    private var mFeedbackToken: List<String>? = null

    @JsonPath(
        "$.shortBylineText.runs[0].navigationEndpoint.browseEndpoint.canonicalBaseUrl",
        "$.longBylineText.runs[0].navigationEndpoint.browseEndpoint.canonicalBaseUrl"
    )
    private var mCanonicalChannelUrl: String? = null

    @JsonPath("$.publishedTimeText.simpleText", "$.publishedTimeText.runs[0].text")
    private var mPublishedTime: String? = null

    @JsonPath("$.viewCountText")
    private var mViewCountText: TextItem? = null

    @JsonPath("$.shortViewCountText")
    private var mShortViewCountText: TextItem? = null

    @JsonPath("$.lengthText")
    private var mLengthText: TextItem? = null

    @JsonPath("$.lengthText.accessibility.accessibilityData.label")
    private var mLengthTextLong: String? = null

    @JsonPath(
        "$.thumbnailOverlays[0].thumbnailOverlayTimeStatusRenderer.text",
        "$.badges[0].liveBadge.label",
        "$.badges[0].upcomingEventBadge.label"
    )
    private var mBadgeText: TextItem? = null

    @JsonPath("$.badges[0].metadataBadgeRenderer.label")
    private var mDescBadgeText: String? = null

    @JsonPath("$.badges[*].metadataBadgeRenderer")
    private var mBadges: List<MetadataBadge>? = null

    // Sometimes live video contains percent watched as first item
    @JsonPath(
        "$.thumbnailOverlays[0].thumbnailOverlayTimeStatusRenderer.style",
        "$.thumbnailOverlays[1].thumbnailOverlayTimeStatusRenderer.style"
    )
    private var mBadgeStyle: String? = null

    @JsonPath("$.trackingParams")
    private var mTrackingParams: String? = null

    @JsonPath("$.thumbnailOverlays[0].thumbnailOverlayResumePlaybackRenderer.percentDurationWatched")
    private var mPercentWatched: Int = -1

    @JsonPath("$.navigationEndpoint.watchEndpoint.startTimeSeconds")
    private var mStartTimeSeconds: Int = 0

    @JsonPath("$.upcomingEventData.upcomingEventText")
    private var mUpcomingEventText: TextItem? = null

    @JsonPath("$.upcomingEventData.startTime")
    private var mUpcomingEventStartTime: String? = null

    @JsonPath("$.richThumbnail.movingThumbnailRenderer.movingThumbnailDetails.thumbnails[0].url")
    private var mRichThumbnailUrl: String? = null

    fun getVideoId(): String? = mVideoId

    fun getPlaylistIndex(): Int = mPlaylistIndex

    fun getPlaylistId(): String? = mPlaylistId

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getChannelThumbnail(): String? = mChannelThumbnail

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getUserName(): CharSequence? = mUserName?.getText()

    fun getChannelId(): String? = mChannelId ?: mMenuChannelId?.get(0)

    fun getCanonicalChannelUrl(): String? = mCanonicalChannelUrl

    fun getPublishedDate(): String? = mPublishedTime

    fun getViewCountText(): CharSequence? = mViewCountText?.getText()

    fun getShortViewCountText(): CharSequence? = mShortViewCountText?.getText()

    fun getLengthText(): String? = mLengthText?.let { Helpers.toString(it.getText()) }

    fun getLengthTextLong(): String? = mLengthTextLong

    fun getBadgeStyle(): String? = mBadgeStyle

    fun isLive(): Boolean = BADGE_STYLE_LIVE == mBadgeStyle

    fun isUpcoming(): Boolean = BADGE_STYLE_UPCOMING == mBadgeStyle

    fun isMovie(): Boolean = BADGE_STYLE_MOVIE == mBadgeStyle

    fun getPercentWatched(): Int = mPercentWatched

    fun getStartTimeSeconds(): Int = mStartTimeSeconds

    fun getTrackingParams(): String? = mTrackingParams

    fun getBadgeText(): String? = mBadgeText?.let { Helpers.toString(it.getText()) }

    /**
     * Mostly it's a 4K label
     */
    /**
     * Not the members' badge: the card has its own label for it (see #getMembersLabel)
     */
    fun getDescBadgeText(): String? {
        val membersLabel = getMembersLabel()

        return if (membersLabel != null && membersLabel == mDescBadgeText) null else mDescBadgeText
    }

    /**
     * See MediaItem#getMembersLabel
     */
    fun getMembersLabel(): String? = MetadataBadge.findMembersLabel(mBadges)

    /**
     * Example: Premieres 10/8/20, 1:00 AM
     */
    fun getUpcomingEventText(): CharSequence? = mUpcomingEventText?.getText()

    /**
     * Event start time in unix format: 1602108000
     */
    fun getUpcomingEventStartTime(): String? = mUpcomingEventStartTime

    /**
     * Animated thumbnail preview in webp format
     */
    fun getRichThumbnailUrl(): String? = mRichThumbnailUrl

    fun getFeedbackToken(): String? = mFeedbackToken?.get(0)

    fun getClickTrackingParams(): String? = mClickTrackingParams

    companion object {
        private const val BADGE_STYLE_LIVE = "LIVE"
        private const val BADGE_STYLE_UPCOMING = "UPCOMING"
        private const val BADGE_STYLE_DEFAULT = "DEFAULT"
        private const val BADGE_STYLE_MOVIE = "BADGE_STYLE_TYPE_YPC"
    }
}
