package com.liskovsoft.mediaserviceinterfaces.data

/**
 * A card of the end screen a creator puts over the last seconds of a video (YouTube's end screen): a video, a playlist,
 * a channel or a link. Where it sits is given in fractions of the video's frame, as the creator placed it.
 */
interface EndScreenItem {
    fun getType(): Int
    fun getTitle(): String?

    /**
     * E.g. the views of a video, the author of a playlist, the site of a link or the description of a channel
     */
    fun getMetadata(): String?

    /**
     * The length of a video (e.g. 36:54) or the size of a playlist (e.g. 104 videos), null for the others
     */
    fun getBadge(): String?

    fun getImageUrl(): String?
    fun getVideoId(): String?

    /**
     * The playlist a playlist card plays its video in
     */
    fun getPlaylistId(): String?

    fun getChannelId(): String?

    /**
     * Where a link card goes (the site itself, not YouTube's redirect to it)
     */
    fun getUrl(): String?

    /**
     * A channel card that subscribes to the channel (the video's own channel)
     */
    fun isSubscribe(): Boolean

    /**
     * Left edge, a fraction of the frame's width
     */
    fun getLeft(): Float

    /**
     * Top edge, a fraction of the frame's height
     */
    fun getTop(): Float

    /**
     * A fraction of the frame's width
     */
    fun getWidth(): Float

    /**
     * Width to height, e.g. 1.78 for a video and 1 for a channel
     */
    fun getAspectRatio(): Float

    /**
     * When the card appears, on the video's time
     */
    fun getStartMs(): Long

    /**
     * When the card goes, on the video's time
     */
    fun getEndMs(): Long

    companion object {
        const val TYPE_VIDEO = 0
        const val TYPE_PLAYLIST = 1
        const val TYPE_CHANNEL = 2
        const val TYPE_LINK = 3
    }
}
