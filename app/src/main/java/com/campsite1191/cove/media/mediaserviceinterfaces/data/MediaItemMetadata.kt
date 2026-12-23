package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface MediaItemMetadata {
    val title: String?
    val secondTitle: CharSequence?
    val description: String?
    val author: String?

    /**
     * The author has YouTube's verified badge (the check after its name).
     */
    val isAuthorVerified: Boolean get() = false
    val authorImageUrl: String?
    val viewCount: String?
    val likeCount: String?
    val dislikeCount: String?
    val subscriberCount: String?
    val publishedDate: String?
    val videoId: String?
    val nextVideo: MediaItem?
    val shuffleVideo: MediaItem?
    val isSubscribed: Boolean
    val isLive: Boolean
    val liveChatKey: String?
    val commentsKey: String?
    val isUpcoming: Boolean
    val channelId: String?
    val params: String?
    val percentWatched: Int
    val likeStatus: Int
    val suggestions: List<MediaGroup?>?
    val playlistInfo: PlaylistInfo?
    val chapters: List<ChapterItem>?
    val notificationStates: List<NotificationState?>?
    val durationMs: Long
    val badgeText: String?

    /**
     * The video only the channel's members watch, now or before everyone else: the label of its badge (see MediaItem.getMembersLabel).
     * Empty when the badge has no label, null for any other video.
     */
    val membersLabel: String? get() = null

    /**
     * The channels of a collaboration, in the order of the byline: the uploader's first (see getChannelId).
     * Empty for the video of one channel.
     */
    val collaborators: List<Collaborator> get() = emptyList()

    /**
     * The number of comments, as YouTube words it in the language of the app ("212", "1.1K").
     * Null when YouTube doesn't tell it, e.g. comments turned off or a live stream.
     */
    val commentCount: String? get() = null

    companion object {
        const val LIKE_STATUS_INDIFFERENT = 0
        const val LIKE_STATUS_LIKE = 1
        const val LIKE_STATUS_DISLIKE = 2
    }
}
