package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem

class YouTubeMediaGroup(type: Int) : MediaGroup {
    private val groupType: Int = type
    private var titleValue: String? = null
    private var mediaItemsValue: List<MediaItem?>? = null

    // Every item, also the ones the Hide content filters left out, while some are (see getAllMediaItems)
    private var allMediaItemsValue: List<MediaItem?>? = null

    var nextPageKeyValue: String? = null

    private var channelUrlValue: String? = null
    private var channelIdValue: String? = null
    private var paramsValue: String? = null
    private var reloadPageKeyValue: String? = null

    override val mediaItems: List<MediaItem?>? get() = mediaItemsValue

    fun updateMediaItems(items: List<MediaItem?>?) {
        mediaItemsValue = items
        allMediaItemsValue = null // not the ones of the items given
    }

    override val allMediaItems: List<MediaItem?>? get() = allMediaItemsValue

    /**
     * Every item of the row, also the ones the Hide content filters left out of the items (see YouTubeHelper.filterIfNeeded).
     * After setMediaItems.
     */
    fun updateAllMediaItems(items: List<MediaItem?>?) {
        allMediaItemsValue = items
    }

    override val title: String? get() = titleValue

    fun updateTitle(title: String?) {
        titleValue = title
    }

    override val type: Int get() = groupType

    override val channelId: String? get() = channelIdValue

    override val channelUrl: String? get() = channelUrlValue

    override val params: String? get() = paramsValue

    override val reloadPageKey: String? get() = reloadPageKeyValue

    /**
     * The videos of a playlist kept on this device, read from here (see BrowseServiceWrapper)
     */
    var isKeptOnDevice: Boolean = false

    override val nextPageKey: String? get() = nextPageKeyValue

    fun updateNextPageKey(nextPageKey: String?) {
        nextPageKeyValue = nextPageKey
    }

    override fun isEmpty(): Boolean = mediaItemsValue == null || requireNotNull(mediaItemsValue).isEmpty()

    override val topic: Int get() = MediaGroup.TOPIC_NONE

    override val isChannelRow: Boolean get() = false

    override val isSearchTopicRow: Boolean get() = false

    override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

    override val filteredVideoCount: Int get() = 0
}
