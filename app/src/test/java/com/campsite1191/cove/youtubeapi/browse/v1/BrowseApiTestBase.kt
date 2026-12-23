package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.items.MusicItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.PlaylistItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

open class BrowseApiTestBase {
    protected fun testThatItemsIsUnique(item1: ItemWrapper, item2: ItemWrapper) {
        var title1: String? = null
        var title2: String? = null

        if (item1.getVideoItem() != null) {
            val videoItem1 = item1.getVideoItem()!!
            val videoItem2 = item2.getVideoItem()!!

            assertNotNull("Video1 title null " + videoItem1.getVideoId(), videoItem1.getTitle())
            assertNotNull("Video2 title null " + videoItem2.getVideoId(), videoItem2.getTitle())

            title1 = videoItem1.getTitle()
            title2 = videoItem2.getTitle()
        } else if (item1.getMusicItem() != null) {
            title1 = item1.getMusicItem()!!.getTitle()
            title2 = item2.getMusicItem()!!.getTitle()
        } else if (item1.getRadioItem() != null) {
            title1 = item1.getRadioItem()!!.getTitle()
            title2 = item2.getRadioItem()!!.getTitle()
        } else if (item1.getPlaylistItem() != null) {
            title1 = item1.getPlaylistItem()!!.getTitle()
            title2 = item2.getPlaylistItem()!!.getTitle()
        } else if (item1.getChannelItem() != null) {
            title1 = item1.getChannelItem()!!.getTitle()
            title2 = item2.getChannelItem()!!.getTitle()
        } else if (item1.getTileItem() != null) {
            title1 = item1.getTileItem()!!.getTitle()
            title2 = item2.getTileItem()!!.getTitle()
        }

        assertNotNull("Video1 not null", title1)
        assertNotNull("Video2 not null", title2)

        assertNotEquals("Music tab continuation is unique", title1, title2)
    }

    protected fun testFields(itemWrapper: ItemWrapper) {
        val playlistItem = itemWrapper.getPlaylistItem()
        val videoItem = itemWrapper.getVideoItem()
        val musicItem = itemWrapper.getMusicItem()

        when {
            playlistItem != null -> testFields(playlistItem)
            videoItem != null -> testFields(videoItem)
            musicItem != null -> testFields(musicItem)
        }
    }

    protected fun testFields(playlistItem: PlaylistItem) {
        assertNotNull("Title not null", playlistItem.getTitle())
        assertNotNull("Description not null", playlistItem.getDescription())
        val playlistId = playlistItem.getPlaylistId()
        assertNotNull("Playlist Id not null", playlistId)
        assertNotNull("Video count not null: $playlistId", playlistItem.getVideoCountText())
        assertNotNull("Channel not null: $playlistId", playlistItem.getChannelId())
        assertNotNull("Thumbs not null: $playlistId", playlistItem.getThumbnails())
    }

    protected fun testFields(videoItem: VideoItem) {
        assertNotNull("Title not null", videoItem.getTitle())
        val videoId = videoItem.getVideoId()
        assertNotNull("Id not null", videoId)
        assertTrue("Time not null or live: $videoId", videoItem.getPublishedDate() != null || videoItem.isLive())
        assertTrue("Length not null or live: $videoId", videoItem.getLengthText() != null || videoItem.isLive())
        // assertNotNull("Channel not null: " + videoId, videoItem.getChannelId());
        assertNotNull("User not null: $videoId", videoItem.getUserName())
        assertNotNull("Thumbs not null: $videoId", videoItem.getThumbnails())

        // Absent in Subscribe section
        // assertNotNull("Views not null: " + videoId, videoItem.getViewCountText());
    }

    protected fun testFields(musicItem: MusicItem) {
        assertNotNull("Title not null", musicItem.getTitle())
        val videoId = musicItem.getVideoId()
        assertNotNull("Id not null", videoId)
        assertNotNull("Time not null: $videoId", musicItem.getPublishedText())
        assertNotNull("Views not null: $videoId", musicItem.getViewCountText())
        assertNotNull("Length not null: $videoId", musicItem.getLengthText())
        assertNotNull("User not null: $videoId", musicItem.getUserName())
        assertNotNull("Thumbs not null: $videoId", musicItem.getThumbnails())

        // Absent in Recommended section
        // assertNotNull("Channel not null: " + videoId, musicItem.getChannelId());
    }
}
