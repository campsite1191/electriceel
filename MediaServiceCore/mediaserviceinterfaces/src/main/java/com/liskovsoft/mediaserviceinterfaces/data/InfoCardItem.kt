package com.liskovsoft.mediaserviceinterfaces.data

/**
 * A card a creator puts partway through a video (YouTube's info card): a teaser that shows for a few seconds from its start, for a
 * video, a playlist, a channel or a link.
 */
@JvmSuppressWildcards
interface InfoCardItem {
    /**
     * One of the TYPE_* constants, -1 for a kind of card this doesn't know
     */
    val type: Int

    /**
     * What the teaser says, as the creator wrote it: the title of a video by default, or something else (e.g. "Like + Subscribe!")
     */
    val teaser: String?

    /**
     * The title of the video, playlist, channel or link the card opens
     */
    val title: String?

    /**
     * E.g. the author of a video ("by ..."), the subscribers of a channel or the description of a link
     */
    val metadata: String?

    /**
     * The length of a video (e.g. 23:32), null for the others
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
     * When the card starts, on the video's time
     */
    val startMs: Long

    /**
     * When the card goes, on the video's time. -1 when it stays to the end.
     */
    val endMs: Long

    /**
     * How long the teaser shows from the start. 0 for a card without one.
     */
    val teaserDurationMs: Long

    companion object {
        const val TYPE_VIDEO = 0
        const val TYPE_PLAYLIST = 1
        const val TYPE_CHANNEL = 2
        const val TYPE_LINK = 3
    }
}
