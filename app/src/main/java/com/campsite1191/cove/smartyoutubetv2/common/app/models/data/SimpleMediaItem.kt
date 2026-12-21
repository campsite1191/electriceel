package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata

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

    override val type: Int get() = mType

    override val isLive: Boolean get() = mIsLive

    override val isUpcoming: Boolean get() = mIsUpcoming

    override val isShorts: Boolean get() = false

    override val isDateMissing: Boolean get() = false

    override val isMovie: Boolean get() = mIsMovie

    override val isShow: Boolean get() = mIsShow

    override val membersLabel: String? get() = mMembersLabel

    override val percentWatched: Int get() = mPercentWatched

    override val startTimeSeconds: Int get() = mStartTimeSeconds

    override val author: String? get() = mAuthor

    override val feedbackToken: String? get() = mFeedbackToken

    override val feedbackToken2: String? get() = mFeedbackToken2

    override val feedbackEndpoint: FeedbackEndpoint? get() = mFeedbackEndpoint

    override val playlistId: String? get() = mPlaylistId

    override val playlistIndex: Int get() = mPlaylistIndex

    override val params: String? get() = mParams

    override val reloadPageKey: String? get() = mReloadPageKey

    override fun hasNewContent(): Boolean = mHasNewContent

    override val id: Int get() = mId

    override val title: String? get() = mTitle

    override val secondTitle: CharSequence? get() = mSecondTitle

    override val videoId: String? get() = mVideoId

    override val contentType: String? get() = mContentType

    override val durationMs: Long get() = 0

    override val badgeText: String? get() = mBadgeText

    override val productionDate: String? get() = null

    override val publishedDate: Long get() = 0

    override val cardImageUrl: String? get() = mCardImageUrl

    override val backgroundImageUrl: String? get() = mBackgroundImageUrl

    override val width: Int get() = 0

    override val height: Int get() = 0

    override val channelId: String? get() = mChannelId

    override val channelHandle: String? get() = null

    override val videoPreviewUrl: String? get() = mVideoPreviewUrl

    override val audioChannelConfig: String get() = ""

    override val purchasePrice: String get() = ""

    override val rentalPrice: String get() = ""

    override val ratingStyle: Int get() = 0

    override val ratingScore: Double get() = 0.0

    override fun hasUploads(): Boolean = false

    override val clickTrackingParams: String? get() = mClickTrackingParams

    override val searchQuery: String? get() = mSearchQuery

    companion object {
        @JvmStatic
        fun from(metadata: MediaItemMetadata): MediaItem {
            val mediaItem = SimpleMediaItem()

            mediaItem.mTitle = metadata.title
            mediaItem.mSecondTitle = metadata.secondTitle
            mediaItem.mVideoId = metadata.videoId

            val playlistInfo = metadata.playlistInfo
            val nextVideo = metadata.nextVideo
            mediaItem.mPlaylistId = if (playlistInfo != null) playlistInfo.playlistId else nextVideo?.playlistId

            mediaItem.mParams = metadata.params
            mediaItem.mChannelId = metadata.channelId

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
                mediaItem.mFeedbackToken = videoMediaItem.feedbackToken
                mediaItem.mFeedbackToken2 = videoMediaItem.feedbackToken2
                mediaItem.mFeedbackEndpoint = videoMediaItem.feedbackEndpoint
            }

            return mediaItem
        }
    }
}
