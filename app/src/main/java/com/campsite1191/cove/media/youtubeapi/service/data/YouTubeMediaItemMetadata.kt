package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo

class YouTubeMediaItemMetadata : MediaItemMetadata {
    private var titleValue: String? = null
    private var secondTitleValue: CharSequence? = null
    private var secondTitleAlt: CharSequence? = null
    private var descriptionValue: String? = null
    private var authorValue: String? = null
    private var authorImageUrlValue: String? = null
    private var isAuthorVerifiedValue: Boolean = false
    private var viewCountValue: String? = null
    private var likesCount: String? = null
    private var dislikesCount: String? = null
    private var publishedDateValue: String? = null
    private var isSubscribedValue: Boolean = false
    private var likeStatusValue: Int = 0
    private var videoIdValue: String? = null
    private var channelIdValue: String? = null
    private var paramsValue: String? = null
    private var percentWatchedValue: Int = 0
    private var nextVideoValue: MediaItem? = null
    private var suggestionsValue: MutableList<MediaGroup?>? = null
    private var isLiveValue: Boolean = false
    private var isUpcomingValue: Boolean = false
    private var playlistInfoValue: PlaylistInfo? = null

    override val title: String? get() = titleValue

    fun updateTitle(title: String?) {
        titleValue = title
    }

    override val secondTitle: CharSequence? get() = secondTitleValue

    fun updateSecondTitle(secondTitle: CharSequence?) {
        secondTitleValue = secondTitle
    }

    override val description: String? get() = descriptionValue

    override val author: String? get() = authorValue

    override val isAuthorVerified: Boolean get() = isAuthorVerifiedValue

    override val authorImageUrl: String? get() = authorImageUrlValue

    override val viewCount: String? get() = viewCountValue

    override val likeCount: String? get() = likesCount

    override val dislikeCount: String? get() = dislikesCount

    override val subscriberCount: String? get() = null

    override val publishedDate: String? get() = publishedDateValue

    override val videoId: String? get() = videoIdValue

    fun updateVideoId(videoId: String?) {
        videoIdValue = videoId
    }

    override val nextVideo: MediaItem? get() = nextVideoValue

    fun updateNextVideo(nextVideo: MediaItem?) {
        nextVideoValue = nextVideo
    }

    override val shuffleVideo: MediaItem? get() = null

    override val isSubscribed: Boolean get() = isSubscribedValue

    override val isLive: Boolean get() = isLiveValue

    override val liveChatKey: String? get() = null

    override val commentsKey: String? get() = null

    override val isUpcoming: Boolean get() = isUpcomingValue

    override val channelId: String? get() = channelIdValue

    override val params: String? get() = paramsValue

    override val percentWatched: Int get() = percentWatchedValue

    override val likeStatus: Int get() = likeStatusValue

    override val suggestions: List<MediaGroup?>? get() = suggestionsValue

    fun applySuggestions(suggestions: List<MediaGroup?>?) {
        @Suppress("UNCHECKED_CAST")
        suggestionsValue = suggestions as MutableList<MediaGroup?>?
    }

    override val playlistInfo: PlaylistInfo? get() = playlistInfoValue

    fun updatePlaylistInfo(playlistInfo: PlaylistInfo?) {
        playlistInfoValue = playlistInfo
    }

    override val chapters: List<ChapterItem>? get() = null

    override val notificationStates: List<NotificationState?>? get() = null

    override val durationMs: Long get() = -1

    override val badgeText: String? get() = null
}
