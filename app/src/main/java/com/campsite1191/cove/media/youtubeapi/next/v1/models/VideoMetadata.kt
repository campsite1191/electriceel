package com.campsite1191.cove.media.youtubeapi.next.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

class VideoMetadata {
    companion object {
        const val LIKE_STATUS_LIKE = "LIKE"
        const val LIKE_STATUS_DISLIKE = "DISLIKE"
        const val LIKE_STATUS_INDIFFERENT = "INDIFFERENT"
    }

    @JsonPath("$.owner.videoOwnerRenderer.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.likeStatus")
    private var mLikeStatus: String? = null

    @JsonPath("$.title.simpleText", "$.title.runs[0].text")
    private var mTitle: String? = null

    @JsonPath(
        "$.viewCount.videoViewCountRenderer.shortViewCount.simpleText",
        "$.shortViewCountText.runs[0].text"
    )
    private var mShortViewCount1: String? = null

    @JsonPath("$.shortViewCountText.runs[1].text")
    private var mShortViewCount2: String? = null

    @JsonPath(
        "$.viewCount.videoViewCountRenderer.viewCount.simpleText",
        "$.viewCountText.simpleText", // YouTube Music
        "$.viewCount.videoViewCountRenderer.viewCount.runs[0].text",
        "$.viewCountText.runs[0].text"
    )
    private var mViewCount1: String? = null

    @JsonPath("$.viewCount.videoViewCountRenderer.viewCount.runs[1].text", "$.viewCountText.runs[1].text")
    private var mViewCount2: String? = null

    @JsonPath("$.likesCount.simpleText", "$.likesCount.runs[0].text")
    private var mLikesCount: String? = null

    @JsonPath("$.dislikesCount.simpleText", "$.dislikesCount.runs[0].text")
    private var mDislikesCount: String? = null

    @JsonPath("$.description.simpleText", "$.description.runs[0].text")
    private var mDescription: String? = null

    @JsonPath("$.publishedTimeText.simpleText", "$.publishedTimeText.runs[0].text")
    private var mPublishedTime: String? = null

    @JsonPath("$.dateText.simpleText", "$.dateText.runs[0].text")
    private var mPublishedDate: String? = null

    @JsonPath("$.thumbnailOverlays[0].thumbnailOverlayResumePlaybackRenderer.percentDurationWatched")
    private var mPercentWatched: Int = 0

    @JsonPath("$.viewCount.videoViewCountRenderer.isLive")
    private var mIsLive: Boolean = false

    @JsonPath("$.badges[0].upcomingEventBadge.label.simpleText")
    private var mUpcomingBadge: String? = null

    /**
     * Appeared in YouTube Music
     */
    @JsonPath("$.byline.runs[0].text")
    private var mByLine: String? = null

    /**
     * Appeared in YouTube Music
     */
    @JsonPath("$.albumName.simpleText")
    private var mAlbumName: String? = null

    fun getVideoId(): String? = mVideoId

    fun getLikeStatus(): String? = mLikeStatus

    fun getTitle(): String? = mTitle

    fun getShortViewCount(): CharSequence? {
        // On live streams short view counter is absent
        return if (mShortViewCount1 != null) ServiceHelper.combineText(mShortViewCount1, mShortViewCount2) else getViewCount()
    }

    fun getViewCount(): CharSequence? = ServiceHelper.combineText(mViewCount1, mViewCount2)

    fun getLikesCount(): String? = mLikesCount

    fun getDislikesCount(): String? = mDislikesCount

    fun getDescription(): String? = mDescription

    fun getPublishedTime(): String? = mPublishedTime

    fun getPublishedDate(): String? = mPublishedDate

    fun getPercentWatched(): Int = mPercentWatched

    fun isLive(): Boolean = mIsLive

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun isUpcoming(): Boolean = mUpcomingBadge != null

    /**
     * Appeared in YouTube Music
     */
    fun getByLine(): String? = mByLine

    /**
     * Appeared in YouTube Music
     */
    fun getAlbumName(): String? = mAlbumName
}
