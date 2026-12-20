package com.liskovsoft.mediaserviceinterfaces.data

interface MediaGroup {
    fun getType(): Int

    fun getMediaItems(): List<MediaItem?>?

    /**
     * Every item of the row in its order: the ones of getMediaItems() and the ones the service's Hide content filters left out of
     * them (see MediaItem.getContentFlags), so a change of the filters can show them without loading the row again.<br/>
     * Null when the filters left none out: getMediaItems() is all of it then.
     */
    fun getAllMediaItems(): List<MediaItem?>? = null

    fun getTitle(): String?

    // Below settings for Channel section group
    fun getChannelId(): String?

    fun getParams(): String?

    fun getReloadPageKey(): String?

    fun getNextPageKey(): String?

    fun getChannelUrl(): String?

    fun isEmpty(): Boolean

    /**
     * What the whole row is about when the service marks it (e.g. a Home music shelf), one of TOPIC_*
     */
    fun getTopic(): Int

    /**
     * Every item of the row is a channel shown as its avatar (e.g. <b>"Top channels you watch"</b> of Home).
     * Not a row of games (e.g. <b>"Top live games"</b>), though a game is a channel too.<br/>
     * Found by its items, unlike its title, which is translated.
     */
    fun isChannelRow(): Boolean

    /**
     * Every item of the row is a topic that opens a search (e.g. <b>"Explore more topics"</b> of Home).<br/>
     * Found by its items, unlike its title, which is translated.
     */
    fun isSearchTopicRow(): Boolean

    /**
     * Which of the rows the service shows on every load the row is (e.g. <b>"Recently uploaded"</b> of Home), one of ROW_KIND_*,
     * or ROW_KIND_NONE (e.g. a row about a topic).<br/>
     * Found by its items, unlike its title, which is translated.
     */
    fun getRowKind(): Int

    /**
     * The videos the service left out of the row before its items (e.g. the watched ones of <b>"Hide watched videos from Home"</b>).
     * Not the cards without a video.<br/>
     * A row left with cards only (e.g. <b>"More music"</b> of <b>"Listen again"</b>) has lost its videos.
     */
    fun getFilteredVideoCount(): Int

    /**
     * The art of the channel behind its page, whole (16:9, not the strip of the website), on the rows of a channel's page.<br/>
     * Null on any other row, or when the channel has none.
     */
    fun getChannelBannerUrl(): String? = null

    /**
     * Whether the account is subscribed to the channel, on the rows of a channel's page (signed out: the channels kept on the
     * device).<br/>
     * Null on any other row, or when it isn't known.
     */
    fun isChannelSubscribed(): Boolean? = null

    companion object {
        const val TYPE_UNDEFINED = -1
        const val TYPE_HOME = 0
        const val TYPE_SEARCH = 1
        const val TYPE_RECOMMENDED = 2
        const val TYPE_HISTORY = 3
        const val TYPE_SUBSCRIPTIONS = 4
        const val TYPE_MUSIC = 5
        const val TYPE_NEWS = 6
        const val TYPE_GAMING = 7
        const val TYPE_USER_PLAYLISTS = 8
        const val TYPE_SUGGESTIONS = 9
        const val TYPE_CHANNEL = 10
        const val TYPE_SETTINGS = 11
        const val TYPE_CHANNEL_UPLOADS = 12
        const val TYPE_KIDS_HOME = 13
        // 14 was Trending, which YouTube removed. Not reused: the sidebar of an older version keeps it.
        const val TYPE_SHORTS = 15
        const val TYPE_NOTIFICATIONS = 16
        const val TYPE_SPORTS = 17
        const val TYPE_MOVIES = 18
        const val TYPE_LIVE = 19
        const val TYPE_MY_VIDEOS = 20
        const val TYPE_PLAYBACK_QUEUE = 21
        const val TYPE_BLOCKED_CHANNELS = 22
        const val TYPE_BLOCKED_AI_CHANNELS = 23
        const val TYPE_WATCH_LATER = 24
        // The videos hidden with the app's Hide, kept on the device (Electric Eel's Unhide section). Not YouTube's.
        const val TYPE_HIDDEN_VIDEOS = 25

        const val TOPIC_NONE = 0
        const val TOPIC_MUSIC = 1
        const val TOPIC_GAMING = 2
        const val TOPIC_SPORTS = 3
        const val TOPIC_NEWS = 4

        const val ROW_KIND_NONE = 0
        const val ROW_KIND_RECOMMENDED = 1
        const val ROW_KIND_RECENTLY_UPLOADED = 2
        const val ROW_KIND_CONTINUE_WATCHING = 3
        const val ROW_KIND_WATCH_LATER = 4
        const val ROW_KIND_SHOWS = 5
        const val ROW_KIND_TOP_CHANNELS = 6
        const val ROW_KIND_SEARCH_TOPICS = 7
        const val ROW_KIND_SHORTS = 8
    }
}
