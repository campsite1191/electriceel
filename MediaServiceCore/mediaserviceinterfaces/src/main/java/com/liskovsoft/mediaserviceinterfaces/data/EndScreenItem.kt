package com.liskovsoft.mediaserviceinterfaces.data

/**
 * A card of the end screen a creator puts over the last seconds of a video (YouTube's end screen): a video, a playlist,
 * a channel or a link. Where it sits is given in fractions of the video's frame, as the creator placed it.
 */
@JvmSuppressWildcards
interface EndScreenItem {
    /**
     * One of the TYPE_* constants, -1 for a kind of card this doesn't know
     */
    val type: Int

    val title: String?

    /**
     * E.g. the views of a video, the author of a playlist, the site of a link or the description of a channel
     */
    val metadata: String?

    /**
     * The length of a video (e.g. 36:54) or the size of a playlist (e.g. 104 videos), null for the others
     */
    val badge: String?

    val imageUrl: String?
    val videoId: String?

    /**
     * The playlist a playlist card plays its video in
     */
    val playlistId: String?

    val channelId: String?

    /**
     * Where a link card goes (the site itself, not YouTube's redirect to it)
     */
    val url: String?

    /**
     * A channel card that subscribes to the channel (the video's own channel)
     */
    val isSubscribe: Boolean

    /**
     * Left edge, a fraction of the frame's width
     */
    val left: Float

    /**
     * Top edge, a fraction of the frame's height
     */
    val top: Float

    /**
     * A fraction of the frame's width
     */
    val width: Float

    /**
     * Width to height, e.g. 1.78 for a video and 1 for a channel
     */
    val aspectRatio: Float

    /**
     * When the card appears, on the video's time
     */
    val startMs: Long

    /**
     * When the card goes, on the video's time
     */
    val endMs: Long

    companion object {
        const val TYPE_VIDEO = 0
        const val TYPE_PLAYLIST = 1
        const val TYPE_CHANNEL = 2
        const val TYPE_LINK = 3
    }
}
