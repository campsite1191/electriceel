package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.WrapperMediaItem
import com.campsite1191.cove.media.youtubeapi.next.gen.*
import com.campsite1191.cove.media.youtubeapi.next.gen.ShelfRenderer
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken
import com.campsite1191.cove.media.youtubeapi.next.gen.itemWrappers
import com.campsite1191.cove.media.youtubeapi.next.gen.items
import com.campsite1191.cove.media.youtubeapi.next.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.next.gen.isChannelRow
import com.campsite1191.cove.media.youtubeapi.next.gen.isEmpty
import com.campsite1191.cove.media.youtubeapi.next.gen.isSearchTopicRow
import java.util.*

internal data class SuggestionsGroup(val shelf: ShelfRenderer) : MediaGroup {
    private var shelves: List<ShelfRenderer>? = null
    constructor(shelves: List<ShelfRenderer>) : this(shelves.last()) {
        this.shelves = shelves
    }
    private var _titleItem: String? = null
        get() = field ?: titleItem
    private var _mediaItemList: List<MediaItem?>? = null
        get() = field ?: mediaItemList
    private var _nextPageKeyVal: String? = null
        get() = if (field == "") null else field ?: nextPageKeyVal
        set(value) {
            field = value ?: ""
        }

    private val titleItem by lazy { shelf.titleProp }
    private val mediaItemList by lazy {
        (shelves?.flatMap { it.itemWrappers ?: emptyList() } ?: shelf.itemWrappers)
            ?.mapIndexed { index, it -> it?.let { WrapperMediaItem(it).apply { updatePlaylistIndex(index) } } }
    }
    private val nextPageKeyVal by lazy { shelf.continuationToken }

    override val type: Int get() {
        return MediaGroup.TYPE_SUGGESTIONS
    }

    override val mediaItems: List<MediaItem?>? get() {
        return _mediaItemList
    }

    fun updateMediaItems(list: List<MediaItem?>?) {
        _mediaItemList = list
    }

    override val title: String? get() {
        return _titleItem
    }

    fun updateTitle(title: String?) {
        _titleItem = title
    }

    override val channelId: String? get() {
        return null
    }

    override val params: String? get() {
        return null
    }

    override val reloadPageKey: String? get() {
        return null
    }

    override val nextPageKey: String? get() {
        return _nextPageKeyVal
    }

    fun updateNextPageKey(key: String?) {
        _nextPageKeyVal = key
    }

    override val channelUrl: String? get() {
        return null
    }

    override fun isEmpty(): Boolean = mediaItems.isNullOrEmpty()

    override val topic: Int get() {
        return MediaGroup.TOPIC_NONE
    }

    override val isChannelRow: Boolean get() {
        return false
    }

    override val isSearchTopicRow: Boolean get() {
        return false
    }

    override val rowKind: Int get() {
        return MediaGroup.ROW_KIND_NONE
    }

    override val filteredVideoCount: Int get() {
        return 0
    }

    companion object {
        fun from(continuation: WatchNextResultContinuation?, baseGroup: MediaGroup?): MediaGroup? {
            if (continuation == null || baseGroup == null) {
                return null
            }

            val newGroup = SuggestionsGroup(ShelfRenderer(null, null, null, null, null, null))

            val mediaItems = ArrayList<MediaItem>()

            val items = continuation.items

            if (items != null) {
                for (i in items.indices) {
                    val itemWrapper = items[i]

                    if (itemWrapper != null) {
                        val mediaItem = WrapperMediaItem(itemWrapper)

                        // In case can't find a position of item inside browse playlist query. So using position inside group instead.
                        if (mediaItem.playlistIndex == -1 && mediaItem.playlistId != null) {
                            mediaItem.updatePlaylistIndex(i)
                        }

                        mediaItem.updateParams(baseGroup.params)
                        mediaItems.add(mediaItem)
                    }
                }
            }

            // Fix duplicated items after previous group reuse
            newGroup.updateMediaItems(mediaItems.ifEmpty { null })
            val nextKey = continuation.continuationToken
            newGroup.updateNextPageKey(nextKey)
            newGroup.updateTitle(baseGroup.title)

            return newGroup
        }
    }
}
