package com.liskovsoft.mediaserviceinterfaces.data

interface MediaItemMetadata {
    fun getTitle(): String?
    fun getSecondTitle(): CharSequence?
    fun getDescription(): String?
    fun getAuthor(): String?
    /**
     * The author has YouTube's verified badge (the check after its name).
     */
    fun isAuthorVerified(): Boolean = false
    fun getAuthorImageUrl(): String?
    fun getViewCount(): String?
    fun getLikeCount(): String?
    fun getDislikeCount(): String?
    fun getSubscriberCount(): String?
    fun getPublishedDate(): String?
    fun getVideoId(): String?
    fun getNextVideo(): MediaItem?
    fun getShuffleVideo(): MediaItem?
    fun isSubscribed(): Boolean
    fun isLive(): Boolean
    fun getLiveChatKey(): String?
    fun getCommentsKey(): String?
    fun isUpcoming(): Boolean
    fun getChannelId(): String?
    fun getParams(): String?
    fun getPercentWatched(): Int
    fun getLikeStatus(): Int
    fun getSuggestions(): List<MediaGroup?>?
    fun getPlaylistInfo(): PlaylistInfo?
    fun getChapters(): List<ChapterItem>?
    fun getNotificationStates(): List<NotificationState?>?
    fun getDurationMs(): Long
    fun getBadgeText(): String?

    /**
     * The video only the channel's members watch, now or before everyone else: the label of its badge (see MediaItem.getMembersLabel).
     * Empty when the badge has no label, null for any other video.
     */
    fun getMembersLabel(): String? = null

    /**
     * The channels of a collaboration, in the order of the byline: the uploader's first (see getChannelId).
     * Empty for the video of one channel.
     */
    fun getCollaborators(): List<Collaborator> = emptyList()

    /**
     * The number of comments, as YouTube words it in the language of the app ("212", "1.1K").
     * Null when YouTube doesn't tell it, e.g. comments turned off or a live stream.
     */
    fun getCommentCount(): String? = null

    companion object {
        const val LIKE_STATUS_INDIFFERENT = 0
        const val LIKE_STATUS_LIKE = 1
        const val LIKE_STATUS_DISLIKE = 2
    }
}
