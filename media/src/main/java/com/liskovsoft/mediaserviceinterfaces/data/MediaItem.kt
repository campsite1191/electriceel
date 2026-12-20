package com.liskovsoft.mediaserviceinterfaces.data

interface MediaItem {
    fun getType(): Int

    /**
     * What the service's Hide content filters found the item to be when its row was made, CONTENT_FLAG_* bits: only the ones the
     * filters of that row look at, so the item is hidden by the filters on now exactly as the row would hide it if it were made again
     * (see ContentFilter of youtubeapi). 0 for an item no filter looked at.
     */
    fun getContentFlags(): Int = 0

    /**
     * The tab of a channel's page the item opens (e.g. <b>"Videos"</b>, <b>"Shorts"</b> at the end of the page), one of CHANNEL_TAB_*: a
     * tile with the icon of the tab and no image. Found by the style of the tile and the name of its icon, which aren't translated.<br/>
     * CHANNEL_TAB_OTHER for a tab with another icon, CHANNEL_TAB_NONE for any other item.
     */
    fun getChannelTab(): Int = CHANNEL_TAB_NONE

    // Music/Video props
    fun isLive(): Boolean
    fun isUpcoming(): Boolean
    fun isShorts(): Boolean

    /**
     * A short that comes without its date: the second title has the channel or the views only (e.g. a shelf of shorts)
     */
    fun isDateMissing(): Boolean

    /**
     * Its thumbnail is taller than it's wide, as the ones of shorts are (e.g. 405x720). False when its size isn't known.
     */
    fun hasPortraitThumbnail(): Boolean = false

    fun getPercentWatched(): Int
    fun getStartTimeSeconds(): Int
    fun getAuthor(): String?
    fun getFeedbackToken(): String?
    fun getFeedbackToken2(): String?
    fun getFeedbackEndpoint(): FeedbackEndpoint?

    // Playlist props
    fun getPlaylistId(): String?
    fun getPlaylistIndex(): Int

    fun getParams(): String? // Replacement for playlist id in channel section (use with caution: such list can't be updated)
    fun getReloadPageKey(): String? // Replacement for playlist id in channel section

    // Channel props
    fun hasNewContent(): Boolean

    // Generic props
    fun getId(): Int
    fun getTitle(): String?

    /**
     * Additional video info such as user, published etc.
     */
    fun getSecondTitle(): CharSequence?

    fun getVideoId(): String?

    /**
     * Mime content type.<br/>
     * Example: <b>"video/mp4"</b>
     */
    fun getContentType(): String?

    /**
     * Video duration in millis.<br/>
     */
    fun getDurationMs(): Long

    fun getBadgeText(): String?
    fun getProductionDate(): String?
    fun getPublishedDate(): Long
    fun getCardImageUrl(): String?
    fun getBackgroundImageUrl(): String?
    fun getWidth(): Int
    fun getHeight(): Int
    fun getChannelId(): String?

    /**
     * Channel handle with the leading "@".<br/>
     * Example: <b>"@handle"</b>
     */
    fun getChannelHandle(): String?

    fun getVideoPreviewUrl(): String?

    /**
     * Num of audio channels.<br/>
     * Example: <b>"2.0"</b>
     */
    fun getAudioChannelConfig(): String

    /**
     * Price in local currency.<br/>
     * Example: <b>"$19.99"</b>
     */
    fun getPurchasePrice(): String

    fun getRentalPrice(): String

    /**
     * Video rating max points.<br/>
     * Example: <b>5</b> (Rating.RATING_5_STARS)
     */
    fun getRatingStyle(): Int

    /**
     * Video rating score.<br/>
     * Example: <b>4.05f</b>
     */
    fun getRatingScore(): Double

    fun isMovie(): Boolean

    /**
     * A show (podcast): a playlist of episodes that opens as a show page (e.g. the cards of Recommended shows).<br/>
     * Found by markers that aren't translated, unlike its badge (e.g. <b>"434 episodes"</b>).
     */
    fun isShow(): Boolean

    /**
     * A video only the channel's members watch, now (<b>"Members only"</b>) or before everyone else (<b>"Members first"</b>): the label of
     * its badge, as YouTube shows it, in the language asked for. Found by the badge's style, which isn't translated.<br/>
     * Empty when the badge has no label, null for any other video.
     */
    fun getMembersLabel(): String? = null

    fun hasUploads(): Boolean
    fun getClickTrackingParams(): String?
    fun getSearchQuery(): String?

    companion object {
        const val TYPE_UNDEFINED = -1
        const val TYPE_VIDEO = 0
        const val TYPE_MUSIC = 1
        const val TYPE_CHANNEL = 2
        const val TYPE_PLAYLIST = 3

        // The tabs of a channel's page (see getChannelTab)
        const val CHANNEL_TAB_NONE = 0
        const val CHANNEL_TAB_OTHER = 1
        const val CHANNEL_TAB_VIDEOS = 2
        const val CHANNEL_TAB_SHORTS = 3
        const val CHANNEL_TAB_LIVE = 4
        const val CHANNEL_TAB_PODCASTS = 5
        const val CHANNEL_TAB_PLAYLISTS = 6
        const val CHANNEL_TAB_RELEASES = 7
        const val CHANNEL_TAB_COURSES = 8

        // What the service's Hide content filters found the item to be (see getContentFlags)
        const val CONTENT_FLAG_SHORTS = 0x1
        const val CONTENT_FLAG_LIVE = 0x2
        const val CONTENT_FLAG_UPCOMING = 0x4
        const val CONTENT_FLAG_WATCHED = 0x8
        const val CONTENT_FLAG_MIX = 0x10
        const val CONTENT_FLAG_STATION = 0x20
    }
}
