package com.liskovsoft.youtubeapi.service.data

import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.browse.v1.models.grid.GridTab
import com.liskovsoft.youtubeapi.browse.v1.models.grid.GridTabContinuation
import com.liskovsoft.youtubeapi.browse.v1.models.sections.Chip
import com.liskovsoft.youtubeapi.browse.v1.models.sections.Section
import com.liskovsoft.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.liskovsoft.youtubeapi.common.models.items.ItemWrapper
import com.liskovsoft.youtubeapi.next.v1.models.SuggestedSection
import com.liskovsoft.youtubeapi.next.v1.result.WatchNextResultContinuation
import com.liskovsoft.youtubeapi.search.v1.models.SearchResult
import com.liskovsoft.youtubeapi.search.v1.models.SearchResultContinuation
import com.liskovsoft.youtubeapi.search.v1.models.SearchSection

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

    override fun getMediaItems(): List<MediaItem?>? = mMediaItems

    fun setMediaItems(items: List<MediaItem?>?) {
        mMediaItems = items
        mAllMediaItems = null // not the ones of the items given
    }

    override fun getAllMediaItems(): List<MediaItem?>? = mAllMediaItems

    /**
     * Every item of the row, also the ones the Hide content filters left out of the items (see YouTubeHelper.filterIfNeeded).
     * After setMediaItems.
     */
    fun setAllMediaItems(items: List<MediaItem?>?) {
        mAllMediaItems = items
    }

    override fun getTitle(): String? = mTitle

    fun setTitle(title: String?) {
        mTitle = title
    }

    override fun getType(): Int = mType

    override fun getChannelId(): String? = mChannelId

    override fun getChannelUrl(): String? = mChannelUrl

    override fun getParams(): String? = mParams

    override fun getReloadPageKey(): String? = mReloadPageKey

    /**
     * The videos of a playlist kept on this device, read from here (see BrowseService2Wrapper)
     */
    var isKeptOnDevice: Boolean = false

    override fun getNextPageKey(): String? = mNextPageKey

    fun setNextPageKey(nextPageKey: String?) {
        mNextPageKey = nextPageKey
    }

    override fun isEmpty(): Boolean = mMediaItems == null || mMediaItems!!.isEmpty()

    override fun getTopic(): Int = MediaGroup.TOPIC_NONE

    override fun isChannelRow(): Boolean = false

    override fun isSearchTopicRow(): Boolean = false

    override fun getRowKind(): Int = MediaGroup.ROW_KIND_NONE

    override fun getFilteredVideoCount(): Int = 0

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

            val newGroup = YouTubeMediaGroup(baseGroup.getType())
            newGroup.mTitle = baseGroup.getTitle()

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

            val newGroup = YouTubeMediaGroup(baseGroup.getType())
            newGroup.mTitle = baseGroup.getTitle()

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

            val newGroup = YouTubeMediaGroup(baseGroup.getType())
            newGroup.mTitle = baseGroup.getTitle()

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

            val newGroup = YouTubeMediaGroup(baseGroup.getType())
            newGroup.mTitle = baseGroup.getTitle()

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

                    val item = YouTubeMediaItem.from(tab, baseGroup.getType())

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
