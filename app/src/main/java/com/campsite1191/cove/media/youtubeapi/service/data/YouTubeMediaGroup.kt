package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Chip
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Section
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.next.v1.models.SuggestedSection
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResultContinuation
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchSection

class YouTubeMediaGroup(type: Int) : MediaGroup {
    private val mType: Int = type
    private var mTitle: String? = null
    private var mMediaItems: List<MediaItem?>? = null

    // Every item, also the ones the Hide content filters left out, while some are (see getAllMediaItems)
    private var mAllMediaItems: List<MediaItem?>? = null

    @JvmField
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

    companion object {
        @JvmStatic
        fun from(browseResult: GridTab?, type: Int): MediaGroup? {
            if (browseResult == null) {
                return null
            }

            return create(YouTubeMediaGroup(type), browseResult.getItemWrappers(), browseResult.getNextPageKey())
        }

        @JvmStatic
        fun from(continuation: GridTabContinuation?, reloadPageKey: String?, groupTitle: String?, groupType: Int): MediaGroup? {
            val baseGroup = YouTubeMediaGroup(groupType)
            baseGroup.mReloadPageKey = reloadPageKey
            val mediaGroup = from(continuation, baseGroup)
            if (mediaGroup is YouTubeMediaGroup) {
                mediaGroup.setTitle(groupTitle)
            }
            return mediaGroup
        }

        @JvmStatic
        fun from(continuation: GridTabContinuation?, baseGroup: MediaGroup?): MediaGroup? {
            if (continuation == null || baseGroup == null) {
                return null
            }

            val newGroup = YouTubeMediaGroup(baseGroup.type)
            newGroup.mTitle = baseGroup.title

            // Subscribed channel view. Add details.
            if (continuation.getBrowseId() != null) {
                newGroup.mChannelId = continuation.getBrowseId()
            }
            if (continuation.getParams() != null) {
                newGroup.mParams = continuation.getParams()
            }
            if (continuation.getCanonicalBaseUrl() != null) {
                newGroup.mChannelUrl = continuation.getCanonicalBaseUrl()
            }

            return create(newGroup, continuation.getItemWrappers(), continuation.getNextPageKey())
        }

        @JvmStatic
        fun from(continuation: WatchNextResultContinuation?, baseGroup: MediaGroup): MediaGroup? {
            if (continuation == null) {
                return null
            }

            val newGroup = YouTubeMediaGroup(baseGroup.type)
            newGroup.mTitle = baseGroup.title

            return create(newGroup, continuation.getItemWrappers(), continuation.getNextPageKey())
        }

        @JvmStatic
        fun from(section: Section?, type: Int): MediaGroup? {
            if (section == null) {
                return null
            }

            val youTubeMediaGroup = YouTubeMediaGroup(type)
            youTubeMediaGroup.mTitle = section.getTitle()
            youTubeMediaGroup.mNextPageKey = section.getNextPageKey()

            return create(youTubeMediaGroup, section.getItemWrappers(), section.getNextPageKey())
        }

        @JvmStatic
        fun from(chip: Chip?, type: Int): MediaGroup? {
            if (chip == null) {
                return null
            }

            val youTubeMediaGroup = YouTubeMediaGroup(type)
            youTubeMediaGroup.mTitle = chip.getTitle()
            youTubeMediaGroup.mNextPageKey = chip.getReloadPageKey()

            return create(youTubeMediaGroup, null, chip.getReloadPageKey())
        }

        @JvmStatic
        fun from(continuation: SectionContinuation?, baseGroup: MediaGroup?): MediaGroup? {
            if (continuation == null || baseGroup == null) {
                return null
            }

            val newGroup = YouTubeMediaGroup(baseGroup.type)
            newGroup.mTitle = baseGroup.title

            return create(newGroup, continuation.getItemWrappers(), continuation.getNextPageKey())
        }

        @JvmStatic
        fun from(searchResult: SearchResult?, type: Int): List<MediaGroup>? {
            if (searchResult == null || searchResult.getSections() == null || searchResult.getSections()!!.isEmpty()) {
                return null
            }

            val result: MutableList<MediaGroup> = ArrayList()

            for (section in searchResult.getSections()!!) {
                from(section, type)?.let { result.add(it) }
            }

            return result
        }

        @JvmStatic
        fun from(searchSection: SearchSection?, type: Int): MediaGroup? {
            if (searchSection == null) {
                return null
            }

            val baseGroup = YouTubeMediaGroup(type)
            baseGroup.setTitle(searchSection.getTitle())

            return create(baseGroup, searchSection.getItemWrappers(), searchSection.getNextPageKey())
        }

        @JvmStatic
        fun from(continuation: SearchResultContinuation?, baseGroup: MediaGroup?): MediaGroup? {
            if (continuation == null || baseGroup == null) {
                return null
            }

            val newGroup = YouTubeMediaGroup(baseGroup.type)
            newGroup.mTitle = baseGroup.title

            return create(newGroup, continuation.getItemWrappers(), continuation.getNextPageKey())
        }

        @JvmStatic
        fun from(chip: Chip?): MediaGroup? {
            if (chip == null) {
                return null
            }

            val youTubeMediaGroup = YouTubeMediaGroup(MediaGroup.TYPE_SUGGESTIONS)
            youTubeMediaGroup.mTitle = chip.getTitle()

            return create(youTubeMediaGroup, chip.getItemWrappers(), chip.getNextPageKey())
        }

        @JvmStatic
        fun from(section: SuggestedSection?): MediaGroup? {
            if (section == null) {
                return null
            }

            val youTubeMediaGroup = YouTubeMediaGroup(MediaGroup.TYPE_SUGGESTIONS)
            youTubeMediaGroup.mTitle = section.getTitle()

            return create(youTubeMediaGroup, section.getItemWrappers(), section.getNextPageKey())
        }

        @JvmStatic
        fun from(sections: List<Section>?, type: Int): List<MediaGroup> {
            val result: MutableList<MediaGroup> = ArrayList()

            if (sections != null && sections.isNotEmpty()) {
                for (section in sections) {
                    // Section contains chips (nested sections) or items. Not both.
                    if (section.getChips() != null) {
                        for (chip in section.getChips()!!) {
                            from(chip, type)?.let { result.add(it) }
                        }
                    } else {
                        from(section, type)?.let { result.add(it) }
                    }
                }
            }

            return result
        }

        @JvmStatic
        fun fromTabs(tabs: List<GridTab>?, type: Int): MediaGroup {
            val youTubeMediaGroup = YouTubeMediaGroup(type)

            return create(youTubeMediaGroup, tabs)
        }

        private fun create(baseGroup: YouTubeMediaGroup, tabs: List<GridTab>?): MediaGroup {
            val mediaItems = ArrayList<MediaItem?>()

            if (tabs != null) {
                for (tab in tabs) {
                    if (tab.isUnselectable()) {
                        continue
                    }

                    val item = YouTubeMediaItem.from(tab, baseGroup.type)

                    mediaItems.add(item)
                }
            }

            // Fix duplicated items after previous group reuse
            baseGroup.mMediaItems = if (mediaItems.isNotEmpty()) mediaItems else null

            return baseGroup
        }

        private fun create(baseGroup: YouTubeMediaGroup, items: List<ItemWrapper>?, nextPageKey: String?): MediaGroup {
            val mediaItems = ArrayList<MediaItem?>()

            if (items != null) {
                for (i in items.indices) {
                    val item = items[i]
                    val mediaItem = YouTubeMediaItem.from(item, i)
                    if (mediaItem != null) {
                        mediaItem.setParams(baseGroup.mParams)
                        mediaItems.add(mediaItem)
                    }
                }
            }

            // Fix duplicated items after previous group reuse
            baseGroup.mMediaItems = if (mediaItems.isNotEmpty()) mediaItems else null
            baseGroup.mNextPageKey = nextPageKey

            YouTubeHelper.filterIfNeeded(baseGroup)

            return baseGroup
        }
    }
}
