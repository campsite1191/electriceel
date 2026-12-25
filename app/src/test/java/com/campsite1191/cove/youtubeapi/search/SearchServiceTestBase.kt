package com.campsite1191.cove.media.youtubeapi.search

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ChannelItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.LockupItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.MusicItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.TileItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.VideoItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.badgeText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.subTitle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.viewCountTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.viewsAndPublishedProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.viewsCountText
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken
import com.campsite1191.cove.media.youtubeapi.next.gen.items
import com.campsite1191.cove.media.youtubeapi.search.gen.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.gen.itemWrappers
import com.campsite1191.cove.media.youtubeapi.search.gen.sections
import org.junit.Assert

internal open class SearchServiceTestBase {
    protected fun checkSearchResultContinuation(searchResult: WatchNextResultContinuation?) {
        Assert.assertNotNull("Search result not null", searchResult)
        Assert.assertNotNull(
            "Search result contains items",
            searchResult?.items
        )
        Assert.assertTrue("Search result contains more than one item", (searchResult?.items?.size ?: 0) > 2)
        Assert.assertNotNull("Search result contains next key", searchResult?.continuationToken)

        val firstWrapper = searchResult?.items?.firstOrNull()
        val tileItem = firstWrapper?.tileRenderer
        val videoItem = firstWrapper?.videoRenderer

        if (tileItem != null) {
            checkSearchResultTileItem(tileItem)
        }

        if (videoItem != null) {
            checkSearchResultVideoItem(videoItem)
        }
    }

    protected fun checkSearchResult(searchResult: SearchResult?) {
        Assert.assertNotNull("Search result not null", searchResult)
        Assert.assertNotNull("Search result contains items", searchResult?.itemWrappers)
        Assert.assertTrue("Search result contains more than one item", (searchResult?.itemWrappers?.size ?: 0) > 2)

        val nextKey = searchResult?.sections?.firstNotNullOfOrNull { it?.nextPageKey }

        Assert.assertNotNull("At least one search result row contains next key", nextKey)

        var atLeastOneTypeFound = false

        searchResult?.itemWrappers?.firstNotNullOfOrNull { it?.videoRenderer }?.let {
            checkSearchResultVideoItem(it)
            atLeastOneTypeFound = true
        }

        searchResult?.itemWrappers?.firstNotNullOfOrNull { it?.gridChannelRenderer ?: it?.compactChannelRenderer ?: it?.pivotChannelRenderer }?.let {
            checkSearchResultChannelItem(it)
            atLeastOneTypeFound = true
        }

        searchResult?.itemWrappers?.firstNotNullOfOrNull { it?.tileRenderer }?.let {
            checkSearchResultTileItem(it)
            atLeastOneTypeFound = true
        }

        searchResult?.itemWrappers?.firstNotNullOfOrNull { it?.lockupViewModel }?.let {
            checkSearchResultLokupItem(it)
            atLeastOneTypeFound = true
        }

        Assert.assertTrue("At least one type of search items is found", atLeastOneTypeFound)
    }

    protected fun checkSearchResultTileItem(videoItem: TileItem?) {
        Assert.assertNotNull("Search result item not null", videoItem)
        Assert.assertTrue("Search result item contains video or channel id", videoItem?.videoIdProp != null || videoItem?.channelIdProp != null)
        Assert.assertNotNull("Search result item contains title", videoItem?.titleProp)
        // assertNotNull("Search result item contains channel id", videoItem.getChannelId()); // not exists in search result
        Assert.assertNotNull("Search result item contains view count", videoItem?.viewCountTextProp)
        // assertNotNull("Search result item contains date", videoItem.getPublishedTime()); // not exists anymore
    }

    protected fun checkSearchResultMusicItem(videoItem: MusicItem?) {
        Assert.assertNotNull("Search result item not null", videoItem)
        Assert.assertNotNull("Search result item contains video id", videoItem?.videoIdProp)
        Assert.assertNotNull("Search result item contains title", videoItem?.titleProp)
        // assertNotNull("Search result item contains channel id", videoItem.getChannelId()); // not exists in search result
        Assert.assertNotNull("Search result item contains view count", videoItem?.viewsCountText)
        Assert.assertNotNull("Search result item contains date", videoItem?.viewsAndPublishedProp)
    }

    protected fun checkSearchResultVideoItem(videoItem: VideoItem?) {
        Assert.assertNotNull("Search result item not null", videoItem)
        Assert.assertNotNull("Search result item contains video id", videoItem?.videoIdProp)
        Assert.assertNotNull("Search result item contains title", videoItem?.titleProp)
        // assertNotNull("Search result item contains channel id", videoItem.getChannelId()); // not exists in search result
        Assert.assertNotNull("Search result item contains view count", videoItem?.viewCountText)
        Assert.assertNotNull("Search result item contains date", videoItem?.publishedTimeText)
    }

    private fun checkSearchResultChannelItem(channelItem: ChannelItem?) {
        Assert.assertNotNull("Search result item not null", channelItem)
        Assert.assertNotNull("Search result item contains channel id", channelItem?.channelIdProp)
        Assert.assertNotNull("Search result item contains title", channelItem?.titleProp)
        Assert.assertNotNull("Search result item contains video count", channelItem?.videoCountText)
        Assert.assertNotNull("Search result item contains subscriber count", channelItem?.subscriberCountText)
    }

    private fun checkSearchResultLokupItem(lockupItem: LockupItem?) {
        Assert.assertNotNull("Search result item not null", lockupItem)
        Assert.assertNotNull("Search result item contains video/channel id", lockupItem?.videoIdProp ?: lockupItem?.channelIdProp)
        Assert.assertNotNull("Search result item contains title", lockupItem?.titleProp)
        if (lockupItem?.videoIdProp != null) {
            Assert.assertNotNull("Search result item contains view count", lockupItem.badgeText)
        }
        Assert.assertNotNull("Search result item contains date", lockupItem?.subTitle)
    }
}
