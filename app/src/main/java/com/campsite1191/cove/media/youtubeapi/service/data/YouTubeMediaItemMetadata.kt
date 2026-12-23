package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo

class YouTubeMediaItemMetadata : MediaItemMetadata {
    private var mTitle: String? = null
    private var mSecondTitle: CharSequence? = null
    private var mSecondTitleAlt: CharSequence? = null
    private var mDescription: String? = null
    private var mAuthor: String? = null
    private var mAuthorImageUrl: String? = null
    private var mIsAuthorVerified: Boolean = false
    private var mViewCount: String? = null
    private var mLikesCount: String? = null
    private var mDislikesCount: String? = null
    private var mPublishedDate: String? = null
    private var mIsSubscribed: Boolean = false
    private var mLikeStatus: Int = 0
    private var mVideoId: String? = null
    private var mChannelId: String? = null
    private var mParams: String? = null
    private var mPercentWatched: Int = 0
    private var mNextVideo: MediaItem? = null
    private var mSuggestions: MutableList<MediaGroup?>? = null
    private var mIsLive: Boolean = false
    private var mIsUpcoming: Boolean = false
    private var mPlaylistInfo: PlaylistInfo? = null

    override val title: String? get() = mTitle

    fun setTitle(title: String?) {
        mTitle = title
    }

    override val secondTitle: CharSequence? get() = mSecondTitle

    fun setSecondTitle(secondTitle: CharSequence?) {
        mSecondTitle = secondTitle
    }

    override val description: String? get() = mDescription

    override val author: String? get() = mAuthor

    override val isAuthorVerified: Boolean get() = mIsAuthorVerified

    override val authorImageUrl: String? get() = mAuthorImageUrl

    override val viewCount: String? get() = mViewCount

    override val likeCount: String? get() = mLikesCount

    override val dislikeCount: String? get() = mDislikesCount

    override val subscriberCount: String? get() = null

    override val publishedDate: String? get() = mPublishedDate

    override val videoId: String? get() = mVideoId

    fun setVideoId(videoId: String?) {
        mVideoId = videoId
    }

    override val nextVideo: MediaItem? get() = mNextVideo

    fun setNextVideo(nextVideo: MediaItem?) {
        mNextVideo = nextVideo
    }

    override val shuffleVideo: MediaItem? get() = null

    override val isSubscribed: Boolean get() = mIsSubscribed

    override val isLive: Boolean get() = mIsLive

    override val liveChatKey: String? get() = null

    override val commentsKey: String? get() = null

    override val isUpcoming: Boolean get() = mIsUpcoming

    override val channelId: String? get() = mChannelId

    override val params: String? get() = mParams

    override val percentWatched: Int get() = mPercentWatched

    override val likeStatus: Int get() = mLikeStatus

    override val suggestions: List<MediaGroup?>? get() = mSuggestions

    fun setSuggestions(suggestions: List<MediaGroup?>?) {
        @Suppress("UNCHECKED_CAST")
        mSuggestions = suggestions as MutableList<MediaGroup?>?
    }

    override val playlistInfo: PlaylistInfo? get() = mPlaylistInfo

    fun setPlaylistInfo(playlistInfo: PlaylistInfo?) {
        mPlaylistInfo = playlistInfo
    }

    override val chapters: List<ChapterItem>? get() = null

    override val notificationStates: List<NotificationState?>? get() = null

    override val durationMs: Long get() = -1

    override val badgeText: String? get() = null
}
