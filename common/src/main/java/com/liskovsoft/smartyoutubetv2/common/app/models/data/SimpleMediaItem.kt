package com.liskovsoft.smartyoutubetv2.common.app.models.data

import com.liskovsoft.mediaserviceinterfaces.data.FeedbackEndpoint
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata

class SimpleMediaItem private constructor() : MediaItem {
    private var mId = 0
    private var mVideoId: String? = null
    private var mPlaylistId: String? = null
    private var mTitle: String? = null
    private var mReloadPageKey: String? = null
    private var mChannelId: String? = null
    private var mCardImageUrl: String? = null
    private var mParams: String? = null
    private var mSecondTitle: CharSequence? = null
    private var mContentType: String? = null
    private var mType = 0
    private var mBackgroundImageUrl: String? = null
    private var mAuthor: String? = null
    private var mPercentWatched = 0
    private var mStartTimeSeconds = 0
    private var mBadgeText: String? = null
    private var mHasNewContent = false
    private var mVideoPreviewUrl: String? = null
    private var mPlaylistIndex = 0
    private var mIsLive = false
    private var mIsUpcoming = false
    private var mIsMovie = false
    private var mIsShow = false
    private var mMembersLabel: String? = null
    private var mSearchQuery: String? = null
    private var mClickTrackingParams: String? = null
    private var mFeedbackToken: String? = null
    private var mFeedbackToken2: String? = null
    private var mFeedbackEndpoint: FeedbackEndpoint? = null

    override fun getType(): Int = mType

    override fun isLive(): Boolean = mIsLive

    override fun isUpcoming(): Boolean = mIsUpcoming

    override fun isShorts(): Boolean = false

    override fun isDateMissing(): Boolean = false

    override fun isMovie(): Boolean = mIsMovie

    override fun isShow(): Boolean = mIsShow

    override fun getMembersLabel(): String? = mMembersLabel

    override fun getPercentWatched(): Int = mPercentWatched

    override fun getStartTimeSeconds(): Int = mStartTimeSeconds

    override fun getAuthor(): String? = mAuthor

    override fun getFeedbackToken(): String? = mFeedbackToken

    override fun getFeedbackToken2(): String? = mFeedbackToken2

    override fun getFeedbackEndpoint(): FeedbackEndpoint? = mFeedbackEndpoint

    override fun getPlaylistId(): String? = mPlaylistId

    override fun getPlaylistIndex(): Int = mPlaylistIndex

    override fun getParams(): String? = mParams

    override fun getReloadPageKey(): String? = mReloadPageKey

    override fun hasNewContent(): Boolean = mHasNewContent

    override fun getId(): Int = mId

    override fun getTitle(): String? = mTitle

    override fun getSecondTitle(): CharSequence? = mSecondTitle

    override fun getVideoId(): String? = mVideoId

    override fun getContentType(): String? = mContentType

    override fun getDurationMs(): Long = 0

    override fun getBadgeText(): String? = mBadgeText

    override fun getProductionDate(): String? = null

    override fun getPublishedDate(): Long = 0

    override fun getCardImageUrl(): String? = mCardImageUrl

    override fun getBackgroundImageUrl(): String? = mBackgroundImageUrl

    override fun getWidth(): Int = 0

    override fun getHeight(): Int = 0

    override fun getChannelId(): String? = mChannelId

    override fun getChannelHandle(): String? = null

    override fun getVideoPreviewUrl(): String? = mVideoPreviewUrl

    override fun getAudioChannelConfig(): String = ""

    override fun getPurchasePrice(): String = ""

    override fun getRentalPrice(): String = ""

    override fun getRatingStyle(): Int = 0

    override fun getRatingScore(): Double = 0.0

    override fun hasUploads(): Boolean = false

    override fun getClickTrackingParams(): String? = mClickTrackingParams

    override fun getSearchQuery(): String? = mSearchQuery

    companion object {
        @JvmStatic
        fun from(metadata: MediaItemMetadata): MediaItem {
            val mediaItem = SimpleMediaItem()

            mediaItem.mTitle = metadata.getTitle()
            mediaItem.mSecondTitle = metadata.getSecondTitle()
            mediaItem.mVideoId = metadata.getVideoId()

            val playlistInfo = metadata.getPlaylistInfo()
            val nextVideo = metadata.getNextVideo()
            mediaItem.mPlaylistId = if (playlistInfo != null) playlistInfo.getPlaylistId() else nextVideo?.getPlaylistId()

            mediaItem.mParams = metadata.getParams()
            mediaItem.mChannelId = metadata.getChannelId()

            return mediaItem
        }

        @JvmStatic
        fun from(video: Video): MediaItem {
            val mediaItem = SimpleMediaItem()

            mediaItem.mId = video.id
            mediaItem.mTitle = video.getTitle()
            mediaItem.mSecondTitle = video.getSecondTitle()
            mediaItem.mContentType = video.category
            mediaItem.mType = video.itemType
            mediaItem.mVideoId = video.videoId
            mediaItem.mChannelId = video.channelId
            mediaItem.mBackgroundImageUrl = video.bgImageUrl
            mediaItem.mCardImageUrl = video.cardImageUrl
            mediaItem.mAuthor = video.author
            mediaItem.mPercentWatched = video.percentWatched.toInt()
            mediaItem.mStartTimeSeconds = video.startTimeSeconds
            mediaItem.mBadgeText = video.badge
            mediaItem.mHasNewContent = video.hasNewContent
            mediaItem.mVideoPreviewUrl = video.previewUrl
            mediaItem.mPlaylistId = video.playlistId
            mediaItem.mPlaylistIndex = video.playlistIndex
            mediaItem.mParams = video.playlistParams
            mediaItem.mReloadPageKey = video.reloadPageKey
            mediaItem.mIsLive = video.isLive
            mediaItem.mIsUpcoming = video.isUpcoming
            mediaItem.mIsMovie = video.isMovie
            mediaItem.mIsShow = video.isShow
            mediaItem.mMembersLabel = video.membersLabel
            mediaItem.mSearchQuery = video.searchQuery
            mediaItem.mClickTrackingParams = video.clickTrackingParams
            val videoMediaItem = video.mediaItem
            if (videoMediaItem != null) {
                mediaItem.mFeedbackToken = videoMediaItem.getFeedbackToken()
                mediaItem.mFeedbackToken2 = videoMediaItem.getFeedbackToken2()
                mediaItem.mFeedbackEndpoint = videoMediaItem.getFeedbackEndpoint()
            }

            return mediaItem
        }
    }
}
