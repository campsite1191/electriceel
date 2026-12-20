package com.liskovsoft.mediaserviceinterfaces.data

/**
 * A card a creator puts partway through a video (YouTube's info card): a teaser that shows for a few seconds from its start, for a
 * video, a playlist, a channel or a link.
 */
interface InfoCardItem {
    fun getType(): Int

    /**
     * What the teaser says, as the creator wrote it: the title of a video by default, or something else (e.g. "Like + Subscribe!")
     */
    fun getTeaser(): String?

    /**
     * The title of the video, playlist, channel or link the card opens
     */
    fun getTitle(): String?

    /**
     * E.g. the author of a video ("by ..."), the subscribers of a channel or the description of a link
     */
    fun getMetadata(): String?

    /**
     * The length of a video (e.g. 23:32), null for the others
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
     * When the card starts, on the video's time
     */
    fun getStartMs(): Long

    /**
     * When the card goes, on the video's time. -1 when it stays to the end.
     */
    fun getEndMs(): Long

    /**
     * How long the teaser shows from the start. 0 for a card without one.
     */
    fun getTeaserDurationMs(): Long

    companion object {
        const val TYPE_VIDEO = 0
        const val TYPE_PLAYLIST = 1
        const val TYPE_CHANNEL = 2
        const val TYPE_LINK = 3
    }
}
