package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.browse.gen.*
import com.campsite1191.cove.media.youtubeapi.browse.gen.AnchoredSectionRenderer
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResultTV
import com.campsite1191.cove.media.youtubeapi.browse.gen.ChipItemWrapper
import com.campsite1191.cove.media.youtubeapi.browse.gen.ContinuationResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.GuideItem
import com.campsite1191.cove.media.youtubeapi.browse.gen.GuideResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.RichSectionRenderer
import com.campsite1191.cove.media.youtubeapi.browse.gen.Shelf
import com.campsite1191.cove.media.youtubeapi.browse.gen.ShelfListWrapper
import com.campsite1191.cove.media.youtubeapi.browse.gen.TabRenderer
import com.campsite1191.cove.media.youtubeapi.browse.gen.collapsibleSubs
import com.campsite1191.cove.media.youtubeapi.browse.gen.firstSubs
import com.campsite1191.cove.media.youtubeapi.browse.gen.liveItems
import com.campsite1191.cove.media.youtubeapi.browse.gen.getPastLiveItems
import com.campsite1191.cove.media.youtubeapi.browse.gen.subscribedChannelId
import com.campsite1191.cove.media.youtubeapi.browse.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.hasNewContent
import com.campsite1191.cove.media.youtubeapi.browse.gen.isRecommended
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.browseId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.GuideMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.HomeFeedbackMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.NotificationMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.TabMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.WrapperMediaItem
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken
import com.campsite1191.cove.media.youtubeapi.next.gen.items
import com.campsite1191.cove.media.youtubeapi.next.gen.rowKind
import com.campsite1191.cove.media.youtubeapi.next.gen.shelves
import com.campsite1191.cove.media.youtubeapi.next.gen.topic
import com.campsite1191.cove.media.youtubeapi.next.gen.isChannelRow
import com.campsite1191.cove.media.youtubeapi.next.gen.isSearchTopicRow
import com.campsite1191.cove.media.youtubeapi.notifications.gen.NotificationsResult
import com.campsite1191.cove.media.youtubeapi.notifications.gen.items
import com.campsite1191.cove.media.youtubeapi.search.gen.SearchSection

/**
 *  Always renders first tab
 */
internal data class BrowseMediaGroup(
    private val browseResult: BrowseResult,
    private val options: MediaGroupOptions,
    private val liveResult: BrowseResult? = null
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?> get() = listOfNotNull(liveResult?.liveItems, browseResult.items).flatten()
    override val nextPageKeyInt: String? get() = browseResult.continuationToken
    override val titleInt: String? get() = browseResult.titleProp
}

/**
 * @param isLiveFirst the live videos of the pages read at once (overrideItems) on top, or their order kept (e.g. of History)
 */
internal data class BrowseMediaGroupTV(
    private val browseResult: BrowseResultTV,
    private val options: MediaGroupOptions,
    private val overrideItems: List<ItemWrapper?>? = null,
    private val overrideKey: String? = null,
    private val isLiveFirst: Boolean = true
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = overrideItems?.let { items -> if (isLiveFirst) items.sortedByDescending { it?.isLive() ?: false } else items } ?: browseResult.items
    override val nextPageKeyInt: String? get() = if (overrideItems != null) overrideKey else browseResult.continuationToken
    override val titleInt: String? get() = null
}

/**
 * Items read before, e.g. kept between visits (see NotificationFeed)
 */
internal data class ItemsMediaGroup(
    private val items: List<ItemWrapper?>,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?> get() = items
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = null
}

internal data class LiveMediaGroup(
    private val liveResult: BrowseResult,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?> get() = listOfNotNull(liveResult.liveItems, liveResult.getPastLiveItems()).flatten()
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = liveResult.titleProp
}

internal data class ContinuationMediaGroup(
    private val continuationResult: ContinuationResult,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = continuationResult.items
    override val nextPageKeyInt: String? get() = continuationResult.continuationToken
    override val titleInt: String? get() = null
}

internal data class WatchNexContinuationMediaGroup(
    private val continuation: WatchNextResultContinuation,
    private val options: MediaGroupOptions,
    private val overrideItems: List<ItemWrapper?>? = null,
    private val overrideKey: String? = null
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = overrideItems?.sortedByDescending { it?.isLive() ?: false } ?: continuation.items ?: lastShelf?.items
    override val nextPageKeyInt: String? get() = if (overrideItems != null) overrideKey else continuation.continuationToken ?: lastShelf?.continuationToken
    override val titleInt: String? get() = null
    private val lastShelf get() = continuation.shelves?.lastOrNull() // Get main content of Channels section and skip SHORTS
}

internal data class RichSectionMediaGroup(
    private val richSectionRenderer: RichSectionRenderer,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = richSectionRenderer.items
    override val nextPageKeyInt: String? get() = richSectionRenderer.continuationToken
    override val titleInt: String? get() = richSectionRenderer.titleProp
}

internal data class ShelfSectionMediaGroup(
    private val shelf: Shelf,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = shelf.items
    override val nextPageKeyInt: String? get() = shelf.continuationToken
    override val titleInt: String? get() = shelf.titleProp
    override val topicInt: Int get() = shelf.shelfRenderer?.topic ?: MediaGroup.TOPIC_NONE
    override fun isChannelRowInt(): Boolean = shelf.shelfRenderer?.isChannelRow() ?: false
    override fun isSearchTopicRowInt(): Boolean = shelf.shelfRenderer?.isSearchTopicRow() ?: false
    override val rowKindInt: Int get() = shelf.shelfRenderer?.rowKind ?: MediaGroup.ROW_KIND_NONE
}

internal data class ItemSectionMediaGroup(
    private val itemSectionRenderer: ShelfListWrapper,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    // Fix row continuation (no next key but has channel) by reporting empty content (will be continued as a chip). Example https://www.youtube.com/@hdtvtest
    private val fixContinuation = nextPageKey == null && channelId != null
    override val itemWrappersInt: List<ItemWrapper?>? get() = if (fixContinuation) null else itemSectionRenderer.items
    override val nextPageKeyInt: String? get() = if (fixContinuation) null else itemSectionRenderer.continuationToken
    override val titleInt: String? get() = itemSectionRenderer.titleProp
    override val channelIdInt: String? get() = itemSectionRenderer.browseId
    override val paramsInt: String? get() = itemSectionRenderer.paramsProp
}

internal data class TabMediaGroup(
    private val tabRenderer: TabRenderer,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = tabRenderer.items
    override val nextPageKeyInt: String? get() = tabRenderer.continuationToken
    override val titleInt: String? get() = tabRenderer.titleProp
    override val channelIdInt: String? get() = tabRenderer.endpoint?.browseId
    override val paramsInt: String? get() = tabRenderer.endpoint?.paramsProp
}

internal data class KidsSectionMediaGroup(
    private val anchoredSectionRenderer: AnchoredSectionRenderer,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = anchoredSectionRenderer.items
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = anchoredSectionRenderer.titleProp

    /**
     * The tiles of Kids have no feedback. "Not interested" by the Home one takes the video out of Recommended at once, while the
     * other sections keep it (tested 2026-12-13, SmartTube #4459): only Recommended's videos have it.
     */
    override fun createMediaItem(itemWrapper: ItemWrapper): WrapperMediaItem = if (anchoredSectionRenderer.isRecommended()) HomeFeedbackMediaItem(itemWrapper) else super.createMediaItem(itemWrapper)
}

internal data class ChipMediaGroup(
    private val chipItemWrapper: ChipItemWrapper,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = chipItemWrapper.continuationToken
    override val titleInt: String? get() = chipItemWrapper.titleProp
}

internal const val SORT_DEFAULT: Int = 0
internal const val SORT_BY_NAME: Int = 1
internal const val SORT_BY_NEW_CONTENT: Int = 2

internal data class GuideMediaGroup(
    private val guideResult: GuideResult,
    private val options: MediaGroupOptions,
    private val sort: Int = SORT_DEFAULT
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = null
    override val mediaItemList by lazy {
        val result = mutableListOf<MediaItem>()

        guideResult.firstSubs?.forEach {
            it?.let { if (it.thumbnail != null) result.add(GuideMediaItem(it)) } // exclude 'special' items
        }

        guideResult.collapsibleSubs?.forEach {
            it?.let { if (it.thumbnail != null) result.add(GuideMediaItem(it)) } // exclude 'special' items
        }

        if (sort == SORT_BY_NAME) result.sortBy { it.title?.lowercase() }

        result
    }
}

internal data class ChannelListMediaGroup(
    private val tabs: List<TabRenderer>,
    private val options: MediaGroupOptions,
    private val sortBy: Int = SORT_DEFAULT,
    // See TabMediaItem
    private val withChannelIds: Boolean = false
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = null
    override val mediaItemList by lazy {
        val result = mutableListOf<MediaItem>()

        val added = mutableSetOf<String>()

        tabs.forEach {
            // Not a channel: All subscriptions, the "A-Z" divider before the channels by name
            if (it.thumbnailsProp == null) {
                return@forEach
            }

            // The recent channels are listed again among the ones by name. Every tab opens the Subscriptions (FEsubscriptions):
            // the channel id in its params tells them apart, else the name.
            val key = it.subscribedChannelId ?: it.title

            if (key != null && !added.add(key)) {
                return@forEach
            }

            result.add(TabMediaItem(it, options.groupType, withChannelIds))
        }

        if (sortBy == SORT_BY_NAME) result.sortBy { it.title?.lowercase() }

        if (sortBy == SORT_BY_NEW_CONTENT) {
            result.sortBy { it.title?.lowercase() }
            result.sortByDescending { it.hasNewContent() }
        }

        result
    }
}

internal data class RecommendedMediaGroup(
    private val guideItem: GuideItem,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = guideItem.titleProp
    override val channelIdInt: String? get() = guideItem.browseId
    override val paramsInt: String? get() = guideItem.paramsProp
}

internal data class ShortsMediaGroup(
    private val items: List<MediaItem?>,
    private val continuation: String? = null,
    private val options: MediaGroupOptions
) : BaseMediaGroup(options) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = continuation
    override val titleInt: String? get() = null
    override val mediaItemList = items
}

internal data class NotificationsMediaGroup(
    private val result: NotificationsResult
) : BaseMediaGroup(MediaGroupOptions.create(groupType = MediaGroup.TYPE_NOTIFICATIONS)) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = null
    override val mediaItemList by lazy { result.items?.mapNotNull { it?.let { NotificationMediaItem(it) } } }
}

internal data class SubscribedShortsMediaGroup(
    private val items: List<ItemWrapper?>
) : BaseMediaGroup(MediaGroupOptions.create(groupType = MediaGroup.TYPE_SHORTS)) {
    override val itemWrappersInt: List<ItemWrapper?> get() = items
    override val nextPageKeyInt: String? get() = null
    override val titleInt: String? get() = null
}

internal data class EmptyMediaGroup(
    private val key: String,
    private val groupType: Int,
    private val groupTitle: String? = null
) : BaseMediaGroup(MediaGroupOptions.create(groupType = groupType)) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String get() = key
    override val titleInt: String? get() = groupTitle
}

internal data class MergedMediaGroup(
    private val options: MediaGroupOptions,
    private val videos: MediaGroup?,
    private val live: MediaGroup?
) : BaseMediaGroup(options) {
    init {
        updateMediaItems(listOfNotNull(live?.mediaItems, videos?.mediaItems).flatten())
    }

    override val itemWrappersInt: List<ItemWrapper?>? get() = null
    override val nextPageKeyInt: String? get() = videos?.nextPageKey
    override val titleInt: String? get() = videos?.title
}

internal data class SearchSectionMediaGroup(
    private val searchSection: SearchSection
) : BaseMediaGroup(MediaGroupOptions.create(groupType = MediaGroup.TYPE_SEARCH)) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = searchSection.itemWrappers
    override val nextPageKeyInt: String? get() = searchSection.nextPageKey
    override val titleInt: String? get() = searchSection.title
}

internal data class SearchContinuationMediaGroup(
    private val continuation: WatchNextResultContinuation
) : BaseMediaGroup(MediaGroupOptions.create(groupType = MediaGroup.TYPE_SEARCH)) {
    override val itemWrappersInt: List<ItemWrapper?>? get() = continuation.items
    override val nextPageKeyInt: String? get() = continuation.continuationToken
    override val titleInt: String? get() = null
}
