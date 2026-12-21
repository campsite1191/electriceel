package com.campsite1191.cove.media.youtubeapi.service.data

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Chip
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.media.youtubeapi.next.v1.models.ButtonStates
import com.campsite1191.cove.media.youtubeapi.next.v1.models.SuggestedSection
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoMetadata
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoOwner
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResult

class YouTubeMediaItemMetadata : MediaItemMetadata {
    companion object {
        private val TAG = YouTubeMediaItemMetadata::class.java.simpleName

        @JvmStatic
        fun from(watchNextResult: WatchNextResult?): YouTubeMediaItemMetadata? {
            if (watchNextResult == null) {
                return null
            }

            val mediaItemMetadata = YouTubeMediaItemMetadata()

            val videoMetadata: VideoMetadata? = watchNextResult.getVideoMetadata()
            val videoOwner: VideoOwner? = watchNextResult.getVideoOwner()
            val videoDetails: VideoItem? = watchNextResult.getVideoDetails()

            if (videoMetadata == null && videoOwner == null && videoDetails == null) {
                Log.e(TAG, "Oops. Next format has been changed. Please upgrade parser.")
            }

            if (videoDetails != null) {
                mediaItemMetadata.mAuthor = Helpers.toString(videoDetails.getUserName())
                mediaItemMetadata.mChannelId = videoDetails.getChannelId()
                mediaItemMetadata.mTitle = videoDetails.getTitle()
                mediaItemMetadata.mVideoId = videoDetails.getVideoId()
                mediaItemMetadata.mPublishedDate = videoDetails.getPublishedDate()

                mediaItemMetadata.mSecondTitle = YouTubeHelper.createInfo(
                    mediaItemMetadata.mAuthor,
                    videoDetails.getPublishedDate(),
                    videoDetails.getViewCountText()
                )
                mediaItemMetadata.mSecondTitleAlt = YouTubeHelper.createInfo(
                    mediaItemMetadata.mAuthor,
                    videoDetails.getPublishedDate(),
                    videoDetails.getShortViewCountText()
                )
            }

            if (videoOwner != null) {
                mediaItemMetadata.mAuthor = videoOwner.getVideoAuthor()
                mediaItemMetadata.mAuthorImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(videoOwner.getThumbnails())
                mediaItemMetadata.mChannelId = videoOwner.getChannelId()
                mediaItemMetadata.mIsAuthorVerified = videoOwner.isVerified()
                val subscribed: Boolean? = videoOwner.isSubscribed()
                mediaItemMetadata.mIsSubscribed = subscribed != null && subscribed
            }

            if (videoMetadata != null) {
                val author = mediaItemMetadata.mAuthor ?: videoMetadata.getByLine()
                val publishedTime = videoMetadata.getPublishedTime() ?: videoMetadata.getAlbumName()
                mediaItemMetadata.mTitle = videoMetadata.getTitle()
                mediaItemMetadata.mSecondTitle = YouTubeHelper.createInfo(
                    author, publishedTime,
                    videoMetadata.getShortViewCount()
                )
                mediaItemMetadata.mSecondTitleAlt = YouTubeHelper.createInfo(
                    author,
                    videoMetadata.getPublishedDate(),
                    videoMetadata.getShortViewCount()
                )
                mediaItemMetadata.mVideoId = videoMetadata.getVideoId()
                mediaItemMetadata.mDescription = videoMetadata.getDescription()
                mediaItemMetadata.mDislikesCount = videoMetadata.getDislikesCount()
                mediaItemMetadata.mLikesCount = videoMetadata.getLikesCount()
                mediaItemMetadata.mViewCount = Helpers.toString(videoMetadata.getViewCount())
                mediaItemMetadata.mPercentWatched = videoMetadata.getPercentWatched()
                mediaItemMetadata.mPublishedDate = videoMetadata.getPublishedDate()
                mediaItemMetadata.mIsLive = videoMetadata.isLive()
                mediaItemMetadata.mIsUpcoming = videoMetadata.isUpcoming()

                val likeStatus = videoMetadata.getLikeStatus()

                if (likeStatus != null) {
                    when (likeStatus) {
                        VideoMetadata.LIKE_STATUS_LIKE -> mediaItemMetadata.mLikeStatus = MediaItemMetadata.LIKE_STATUS_LIKE
                        VideoMetadata.LIKE_STATUS_DISLIKE -> mediaItemMetadata.mLikeStatus = MediaItemMetadata.LIKE_STATUS_DISLIKE
                    }
                }
            }

            mediaItemMetadata.mNextVideo = YouTubeMediaItem.from(watchNextResult.getNextVideo())

            val suggestedSections = watchNextResult.getSuggestedSections()

            if (suggestedSections != null) {
                mediaItemMetadata.mSuggestions = ArrayList()

                for (section in suggestedSections) {
                    if (section.getChips() != null) {
                        // Contains multiple nested sections
                        for (chip in section.getChips()!!) {
                            mediaItemMetadata.mSuggestions!!.add(YouTubeMediaGroup.from(chip))
                        }
                    }

                    mediaItemMetadata.mSuggestions!!.add(YouTubeMediaGroup.from(section))
                }
            }

            val buttonStates: ButtonStates? = watchNextResult.getButtonStates()

            // Alt path to get like/subscribe status (when no such info in metadata section, e.g. YouTube Music items)
            if (buttonStates != null) {
                if (buttonStates.isSubscribeToggled() != null) {
                    mediaItemMetadata.mIsSubscribed = buttonStates.isSubscribeToggled()!!
                }

                if (buttonStates.isLikeToggled() != null && buttonStates.isLikeToggled()!!) {
                    mediaItemMetadata.mLikeStatus = MediaItemMetadata.LIKE_STATUS_LIKE
                }

                if (buttonStates.isDislikeToggled() != null && buttonStates.isDislikeToggled()!!) {
                    mediaItemMetadata.mLikeStatus = MediaItemMetadata.LIKE_STATUS_DISLIKE
                }

                if (buttonStates.getChannelId() != null) {
                    mediaItemMetadata.mChannelId = buttonStates.getChannelId()
                }
            }

            return mediaItemMetadata
        }
    }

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
