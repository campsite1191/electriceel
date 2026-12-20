package com.liskovsoft.youtubeapi.service.data

import android.util.Log
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper
import com.liskovsoft.mediaserviceinterfaces.data.ChapterItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.mediaserviceinterfaces.data.NotificationState
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.browse.v1.models.sections.Chip
import com.liskovsoft.youtubeapi.common.models.items.VideoItem
import com.liskovsoft.youtubeapi.next.v1.models.ButtonStates
import com.liskovsoft.youtubeapi.next.v1.models.SuggestedSection
import com.liskovsoft.youtubeapi.next.v1.models.VideoMetadata
import com.liskovsoft.youtubeapi.next.v1.models.VideoOwner
import com.liskovsoft.youtubeapi.next.v1.result.WatchNextResult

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

    override fun getTitle(): String? = mTitle

    fun setTitle(title: String?) {
        mTitle = title
    }

    override fun getSecondTitle(): CharSequence? = mSecondTitle

    fun setSecondTitle(secondTitle: CharSequence?) {
        mSecondTitle = secondTitle
    }

    override fun getDescription(): String? = mDescription

    override fun getAuthor(): String? = mAuthor

    override fun isAuthorVerified(): Boolean = mIsAuthorVerified

    override fun getAuthorImageUrl(): String? = mAuthorImageUrl

    override fun getViewCount(): String? = mViewCount

    override fun getLikeCount(): String? = mLikesCount

    override fun getDislikeCount(): String? = mDislikesCount

    override fun getSubscriberCount(): String? = null

    override fun getPublishedDate(): String? = mPublishedDate

    override fun getVideoId(): String? = mVideoId

    fun setVideoId(videoId: String?) {
        mVideoId = videoId
    }

    override fun getNextVideo(): MediaItem? = mNextVideo

    fun setNextVideo(nextVideo: MediaItem?) {
        mNextVideo = nextVideo
    }

    override fun getShuffleVideo(): MediaItem? = null

    override fun isSubscribed(): Boolean = mIsSubscribed

    override fun isLive(): Boolean = mIsLive

    override fun getLiveChatKey(): String? = null

    override fun getCommentsKey(): String? = null

    override fun isUpcoming(): Boolean = mIsUpcoming

    override fun getChannelId(): String? = mChannelId

    override fun getParams(): String? = mParams

    override fun getPercentWatched(): Int = mPercentWatched

    override fun getLikeStatus(): Int = mLikeStatus

    override fun getSuggestions(): List<MediaGroup?>? = mSuggestions

    fun setSuggestions(suggestions: List<MediaGroup?>?) {
        @Suppress("UNCHECKED_CAST")
        mSuggestions = suggestions as MutableList<MediaGroup?>?
    }

    override fun getPlaylistInfo(): PlaylistInfo? = mPlaylistInfo

    fun setPlaylistInfo(playlistInfo: PlaylistInfo?) {
        mPlaylistInfo = playlistInfo
    }

    override fun getChapters(): List<ChapterItem>? = null

    override fun getNotificationStates(): List<NotificationState?>? = null

    override fun getDurationMs(): Long = -1

    override fun getBadgeText(): String? = null
}
