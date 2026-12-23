package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.browse.ShortsProbe
import com.campsite1191.cove.media.youtubeapi.common.models.gen.*
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getPercentWatched
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getVideoId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isEmpty
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isMix
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isShorts
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isStation
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isUpcoming
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.WrapperMediaItem
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistOrder
import com.campsite1191.cove.media.youtubeapi.service.internal.ContentFilter

internal abstract class BaseMediaGroup(private val options: MediaGroupOptions) : MediaGroup {
    private var _titleItem: String? = null
        get() = field ?: titleItem
    private var _mediaItemList: List<MediaItem?>? = null
        get() = field ?: mediaItemList
    private var nextPageKeyVal: String? = null
        get() = if (field == "") null else field ?: nextPageKeyItem
        set(value) {
            field = value ?: ""
        }

    // The videos the filters left out, counted while the items are made
    private var filteredCount = 0

    // Every item, also the ones the filters left out, while some are (see getAllMediaItems)
    private var allItemList: List<MediaItem?>? = null

    // The items were given (see setMediaItems): the ones made here aren't the row's any more
    private var isMediaItemListSet = false

    // The rows of a channel's page: the art of the channel and whether the account is subscribed to it (see BrowseService.getBrowseRowsTV)
    private var _channelBannerUrl: String? = null
    private var channelSubscribed: Boolean? = null

    // The videos YouTube serves as shorts though their tiles don't say so (see probeShorts)
    private var probedShortIds: Set<String> = emptySet()

    private val titleItem by lazy { getTitleInt() }
    protected open val mediaItemList: List<MediaItem?>? by lazy {
        val items = getItemWrappersInt()?.mapIndexedNotNull { index, wrapper ->
            wrapper
                ?.let {
                    if (it.isEmpty()) {
                        countFiltered(it.getVideoId())
                        null
                    } else {
                        it
                    }
                }
                ?.let {
                    createMediaItem(it).apply {
                        setPlaylistIndex(index)
                        // A short as everything tells one, with the guess for the tiles of its client (see YouTubeHelper.isShort): the card
                        // and the player read the mark (see Video.from), which can't tell the legacy UI's tiles
                        if (videoId in probedShortIds || YouTubeHelper.isShort(this, options.enableLegacyUI)) setShorts(true)
                        setContentFlags(findContentFlags(it, this))
                    }
                }
        } ?: return@lazy null

        val hiddenFlags = ContentFilter.getHiddenFlags(options)
        val shown = mutableListOf<MediaItem>()
        val all = mutableListOf<MediaItem>()

        for (item in items) {
            // Counted though it's on the other row, as it was before it's looked at there
            if ((item.contentFlags and hiddenFlags) != 0) {
                countFiltered(item.videoId)

                if (!isOnOtherPart(item)) all.add(item)

                continue
            }

            if (isOnOtherPart(item)) continue

            shown.add(item)
            all.add(item)
        }

        // Watch later and Liked videos on top, then by title. Or as YouTube gives them (see BrowseService.getMyPlaylistsByLastEdited).
        val isSorted = options.groupType == MediaGroup.TYPE_USER_PLAYLISTS && options.playlistsByTitle

        if (all.size != shown.size) {
            allItemList = if (isSorted) PlaylistOrder.sort(all) else all
        }

        if (isSorted) PlaylistOrder.sort(shown) else shown
    }
    private val nextPageKeyItem by lazy { getNextPageKeyInt() }
    private val paramsItem by lazy { getParamsInt() }
    private val channelIdItem by lazy { getChannelIdInt() }

    protected abstract fun getItemWrappersInt(): List<ItemWrapper?>?
    protected abstract fun getNextPageKeyInt(): String?
    protected abstract fun getTitleInt(): String?
    protected open fun getParamsInt(): String? = null
    protected open fun getChannelIdInt(): String? = null
    protected open fun getTopicInt(): Int = MediaGroup.TOPIC_NONE
    protected open fun isChannelRowInt(): Boolean = false
    protected open fun isSearchTopicRowInt(): Boolean = false
    protected open fun getRowKindInt(): Int = MediaGroup.ROW_KIND_NONE

    /**
     * The item of the row for the tile (see mediaItemList)
     */
    protected open fun createMediaItem(itemWrapper: ItemWrapper): WrapperMediaItem = WrapperMediaItem(itemWrapper)

    override val type: Int get() {
        return options.groupType
    }

    override val mediaItems: List<MediaItem?>? get() {
        return _mediaItemList
    }

    override val allMediaItems: List<MediaItem?>? get() {
        if (isMediaItemListSet) {
            return null
        }

        // The items are made first
        return if (mediaItemList == null) null else allItemList
    }

    fun setMediaItems(list: List<MediaItem?>?) {
        _mediaItemList = list
        isMediaItemListSet = true
    }

    override val title: String? get() {
        return _titleItem
    }

    fun setTitle(title: String?) {
        _titleItem = title
    }

    override val channelId: String? get() {
        return channelIdItem
    }

    override val params: String? get() {
        return paramsItem
    }

    override val reloadPageKey: String? get() {
        return null
    }

    override val nextPageKey: String? get() {
        return nextPageKeyVal
    }

    fun setNextPageKey(key: String?) {
        nextPageKeyVal = key
    }

    override val channelUrl: String? get() {
        return null
    }

    override val channelBannerUrl: String? get() {
        return _channelBannerUrl
    }

    fun setChannelBannerUrl(url: String?) {
        _channelBannerUrl = url
    }

    override val isChannelSubscribed: Boolean? get() {
        return channelSubscribed
    }

    fun setChannelSubscribed(subscribed: Boolean?) {
        channelSubscribed = subscribed
    }

    override fun isEmpty(): Boolean = _mediaItemList.isNullOrEmpty()

    override val topic: Int get() {
        return getTopicInt()
    }

    override val isChannelRow: Boolean get() {
        return isChannelRowInt()
    }

    override val isSearchTopicRow: Boolean get() {
        return isSearchTopicRowInt()
    }

    override val rowKind: Int get() {
        // The row of shorts of a feed split by kind (e.g. History's)
        return if (options.part == FeedPart.SHORTS) MediaGroup.ROW_KIND_SHORTS else getRowKindInt()
    }

    /**
     * The row of a feed split by kind the group is, kept by its next pages (see BrowseService.continueGroupTV)
     */
    internal val part: FeedPart
        get() = options.part

    /**
     * The Playlists section by title, or as YouTube gives it, kept by its next pages (see BrowseService.continueGroupTV)
     */
    internal val playlistsByTitle: Boolean
        get() = options.playlistsByTitle

    /**
     * A feed split by kind (see MediaGroupOptions.part): asks YouTube which of its videos are shorts that their tiles don't mark (see
     * ShortsProbe), so they go on the row of shorts, not on the row of videos (e.g. a short of 0:25 in Watch later). Before its items
     * are read, off the main thread.
     */
    internal fun probeShorts() {
        if (options.part == FeedPart.ALL) {
            return
        }

        val items = getItemWrappersInt()?.mapNotNull { wrapper -> wrapper?.takeUnless { it.isEmpty() }?.let { WrapperMediaItem(it) } }

        probedShortIds = ShortsProbe.findShorts(items, options.enableLegacyUI)
    }

    /**
     * The items the filters kept, as they came (e.g. to be kept between the runs, see HistoryShortsCache)
     */
    internal fun getKeptItemWrappers(): List<ItemWrapper> = mediaItems?.mapNotNull { (it as? WrapperMediaItem)?.itemWrapper } ?: emptyList()

    /**
     * What the filters look at in the item (see MediaItem.getContentFlags). A short as everything tells one (see YouTubeHelper.isShort),
     * in every section: Hide shorts hides the ones the grids of shorts show.
     */
    private fun findContentFlags(wrapper: ItemWrapper, item: WrapperMediaItem): Int {
        var flags = 0

        if (YouTubeHelper.isShort(item, options.enableLegacyUI)) {
            flags = flags or MediaItem.CONTENT_FLAG_SHORTS
        }
        if (wrapper.isLive()) flags = flags or MediaItem.CONTENT_FLAG_LIVE
        if (wrapper.isUpcoming()) flags = flags or MediaItem.CONTENT_FLAG_UPCOMING
        if ((wrapper.getPercentWatched() ?: 0) > 80 && !wrapper.isLive()) flags = flags or MediaItem.CONTENT_FLAG_WATCHED
        if (wrapper.isMix()) flags = flags or MediaItem.CONTENT_FLAG_MIX
        if (wrapper.isStation()) flags = flags or MediaItem.CONTENT_FLAG_STATION

        return flags
    }

    /**
     * The item is on the other row of a feed split by kind (see MediaGroupOptions.part). It's not filtered out, so it isn't counted.
     * A short (see YouTubeHelper.isShort) that only looks like one is marked as one on the row of shorts, which has the cards of
     * shorts. One YouTube serves as a short is marked already (see probeShorts).
     */
    private fun isOnOtherPart(item: WrapperMediaItem): Boolean {
        if (options.part == FeedPart.ALL) {
            return false
        }

        val isShorts = YouTubeHelper.isShort(item, options.enableLegacyUI)

        if (isShorts && options.part == FeedPart.SHORTS) {
            item.setShorts(true)
        }

        return isShorts != (options.part == FeedPart.SHORTS)
    }

    override val filteredVideoCount: Int get() {
        // The items are made first
        return if (mediaItemList == null) 0 else filteredCount
    }

    private fun countFiltered(videoId: String?) {
        if (videoId != null) {
            filteredCount++
        }
    }
}
