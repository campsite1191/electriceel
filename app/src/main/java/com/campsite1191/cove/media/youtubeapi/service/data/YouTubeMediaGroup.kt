package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem

class YouTubeMediaGroup(type: Int) : MediaGroup {
    private val mType: Int = type
    private var mTitle: String? = null
    private var mMediaItems: List<MediaItem?>? = null

    // Every item, also the ones the Hide content filters left out, while some are (see getAllMediaItems)
    private var mAllMediaItems: List<MediaItem?>? = null

        var mNextPageKey: String? = null

    private var mChannelUrl: String? = null
    private var mChannelId: String? = null
    private var mParams: String? = null
    private var mReloadPageKey: String? = null

    override val mediaItems: List<MediaItem?>? get() = mMediaItems

    fun setMediaItems(items: List<MediaItem?>?) {
        mMediaItems = items
        mAllMediaItems = null // not the ones of the items given
    }

    override val allMediaItems: List<MediaItem?>? get() = mAllMediaItems

    /**
     * Every item of the row, also the ones the Hide content filters left out of the items (see YouTubeHelper.filterIfNeeded).
     * After setMediaItems.
     */
    fun setAllMediaItems(items: List<MediaItem?>?) {
        mAllMediaItems = items
    }

    override val title: String? get() = mTitle

    fun setTitle(title: String?) {
        mTitle = title
    }

    override val type: Int get() = mType

    override val channelId: String? get() = mChannelId

    override val channelUrl: String? get() = mChannelUrl

    override val params: String? get() = mParams

    override val reloadPageKey: String? get() = mReloadPageKey

    /**
     * The videos of a playlist kept on this device, read from here (see BrowseService2Wrapper)
     */
    var isKeptOnDevice: Boolean = false

    override val nextPageKey: String? get() = mNextPageKey

    fun setNextPageKey(nextPageKey: String?) {
        mNextPageKey = nextPageKey
    }

    override fun isEmpty(): Boolean = mMediaItems == null || mMediaItems!!.isEmpty()

    override val topic: Int get() = MediaGroup.TOPIC_NONE

    override val isChannelRow: Boolean get() = false

    override val isSearchTopicRow: Boolean get() = false

    override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

    override val filteredVideoCount: Int get() = 0
}
