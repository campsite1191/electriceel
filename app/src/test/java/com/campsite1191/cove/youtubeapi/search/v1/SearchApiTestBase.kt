package com.campsite1191.cove.media.youtubeapi.search.v1

import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.ChannelItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.MusicItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResultContinuation
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

open class SearchApiTestBase {
    protected fun checkSearchResultContinuation(searchResult: SearchResultContinuation?) {
        assertNotNull("Search result not null", searchResult)

        val result = searchResult!!
        assertNotNull("Search result contains items", result.getItemWrappers())
        assertTrue("Search result contains more than one item", result.getItemWrappers()!!.size > 2)
        assertNotNull("Search result contains next key", result.getNextPageKey())

        val firstWrapper = result.getItemWrappers()!![0]
        val tileItem = firstWrapper.getTileItem()
        val videoItem = firstWrapper.getVideoItem()

        if (tileItem != null) {
            checkSearchResultTileItem(tileItem)
        }

        if (videoItem != null) {
            checkSearchResultVideoItem(videoItem)
        }
    }

    protected fun checkSearchResult(searchResult: SearchResult?) {
        assertNotNull("Search result not null", searchResult)

        val result = searchResult!!
        assertNotNull("Search result contains items", result.getItemWrappers())
        assertTrue("Search result contains more than one item", result.getItemWrappers()!!.size > 2)

        var nexKey: String? = null

        for (section in result.getSections()!!) {
            if (section.getNextPageKey() != null) {
                nexKey = section.getNextPageKey()
                break
            }
        }

        assertNotNull("At least one search result row contains next key", nexKey)

        for (wrapper in result.getItemWrappers()!!) {
            val videoItem = wrapper.getVideoItem()
            if (videoItem != null) {
                checkSearchResultVideoItem(videoItem)
                break
            }
        }

        for (wrapper in result.getItemWrappers()!!) {
            val channelItem = wrapper.getChannelItem()
            if (channelItem != null) {
                checkSearchResultChannelItem(channelItem)
                break
            }
        }
    }

    protected fun checkSearchResultTileItem(videoItem: TileItem?) {
        assertNotNull("Search result item not null", videoItem)

        val item = videoItem!!
        assertTrue("Search result item contains video or channel id", item.getVideoId() != null || item.getChannelId() != null)
        assertNotNull("Search result item contains title", item.getTitle())
        // assertNotNull("Search result item contains channel id", videoItem.getChannelId()); // not exists in search result
        assertNotNull("Search result item contains view count", item.getViewCountText())
        // assertNotNull("Search result item contains date", videoItem.getPublishedTime()); // not exists anymore
    }

    protected fun checkSearchResultMusicItem(videoItem: MusicItem?) {
        assertNotNull("Search result item not null", videoItem)

        val item = videoItem!!
        assertNotNull("Search result item contains video id", item.getVideoId())
        assertNotNull("Search result item contains title", item.getTitle())
        // assertNotNull("Search result item contains channel id", videoItem.getChannelId()); // not exists in search result
        assertNotNull("Search result item contains view count", item.getViewCountText())
        assertNotNull("Search result item contains date", item.getPublishedText())
    }

    protected fun checkSearchResultVideoItem(videoItem: VideoItem?) {
        assertNotNull("Search result item not null", videoItem)

        val item = videoItem!!
        assertNotNull("Search result item contains video id", item.getVideoId())
        assertNotNull("Search result item contains title", item.getTitle())
        // assertNotNull("Search result item contains channel id", videoItem.getChannelId()); // not exists in search result
        assertNotNull("Search result item contains view count", item.getViewCountText())
        assertNotNull("Search result item contains date", item.getPublishedDate())
    }

    private fun checkSearchResultChannelItem(channelItem: ChannelItem) {
        assertNotNull("Search result item not null", channelItem)
        assertNotNull("Search result item contains channel id", channelItem.getChannelId())
        assertNotNull("Search result item contains title", channelItem.getTitle())
        assertNotNull("Search result item contains video count", channelItem.getVideoCountText())
        assertNotNull("Search result item contains subscriber count", channelItem.getSubscriberCountText())
    }
}
