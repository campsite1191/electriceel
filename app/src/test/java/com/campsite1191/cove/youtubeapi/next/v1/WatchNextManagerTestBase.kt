package com.campsite1191.cove.media.youtubeapi.next.v1

import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.media.youtubeapi.next.v1.models.NextVideo
import com.campsite1191.cove.media.youtubeapi.next.v1.models.Playlist
import com.campsite1191.cove.media.youtubeapi.next.v1.models.SuggestedSection
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoMetadata
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoOwner
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResult
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

open class WatchNextManagerTestBase {
    fun checkWatchNextResultFields(watchNextResult: WatchNextResult?) {
        assertNotNull("Watch next not empty", watchNextResult)

        val result = watchNextResult!!
        checkFields(result.getVideoMetadata())
        checkFields(result.getVideoOwner())
        checkFields(result.getNextVideo(), result.getPlaylist() != null)
        checkSuggestedSection(result.getSuggestedSections()!![0])
    }

    fun checkSignedWatchNextResultFields(watchNextResult: WatchNextResult?) {
        assertNotNull("Watch next not empty", watchNextResult)

        val result = watchNextResult!!
        checkFields(result.getVideoMetadata())
        checkSignedFields(result.getVideoOwner())
        checkFields(result.getNextVideo(), false)
        checkSuggestedSection(result.getSuggestedSections()!![0])
    }

    fun checkSignedPlaylistWatchNextResultFields(watchNextResult: WatchNextResult?) {
        assertNotNull("Watch next not empty", watchNextResult)

        val result = watchNextResult!!
        checkFields(result.getVideoMetadata())
        checkSignedFields(result.getVideoOwner())
        checkFields(result.getNextVideo(), true)
        // Skip first playlist row 'cause not all fields present here
        checkSuggestedSection(result.getSuggestedSections()!![1])
        checkPlaylist(result.getPlaylist())
    }

    private fun checkSuggestedSection(suggestedSection: SuggestedSection?) {
        assertNotNull("Watch next contains rows", suggestedSection)

        val section = suggestedSection!!
        assertNotNull("Row has title", section.getTitle())
        assertNotNull("Row has continuation data", section.getNextPageKey())

        val suggestedItem = section.getItemWrappers()!![0].getVideoItem()

        checkSuggestedItem(suggestedItem)
    }

    private fun checkSuggestedItem(videoItem: VideoItem?) {
        val item = videoItem!!
        val videoId = item.getVideoId()
        assertNotNull("Suggested item has title: $videoId", item.getTitle())
        assertNotNull("Suggested item has video id: $videoId", videoId)
        assertNotNull("Suggested item has user name: $videoId", item.getUserName())
        assertNotNull("Suggested item has channel id: $videoId", item.getChannelId())
        assertTrue(
            "Suggested item has view count: $videoId",
            item.getViewCountText() != null || item.getShortViewCountText() != null || item.isLive()
        )
        assertTrue("Suggested item has length: $videoId", item.getLengthText() != null || item.isLive())
        assertNotNull("Suggested item has thumbnails: $videoId", item.getThumbnails())
        assertTrue("Suggested item thumbnails not empty: $videoId", item.getThumbnails()!!.size > 0)
    }

    private fun checkFields(videoMetadata: VideoMetadata?) {
        assertNotNull("Video metadata not empty", videoMetadata)

        val metadata = videoMetadata!!
        assertNotNull("Video metadata has video id", metadata.getVideoId())
        assertNotNull("Video metadata has title", metadata.getTitle())
        assertNotNull("Video metadata has description", metadata.getDescription())
        assertNotNull("Video metadata has published date", metadata.getPublishedDate())
        assertNotNull("Video metadata has view count", metadata.getViewCount())
        assertNotNull("Video metadata has like status", metadata.getLikeStatus())
    }

    private fun checkSignedFields(videoOwner: VideoOwner?) {
        assertNotNull("Video contains subscribe status", videoOwner?.isSubscribed())
        checkFields(videoOwner)
    }

    private fun checkFields(videoOwner: VideoOwner?) {
        assertNotNull("Video owner not empty", videoOwner)

        val owner = videoOwner!!
        assertNotNull("Video owner has channel id", owner.getChannelId())
        assertNotNull("Video owner has subscriber count", owner.getSubscriberCount())
        assertNotNull("Video owner has author name", owner.getVideoAuthor())
    }

    private fun checkFields(nextVideo: NextVideo?, isPlaylist: Boolean) {
        assertNotNull("Next video not empty", nextVideo)

        val video = nextVideo!!
        assertNotNull("Next video has video id", video.getVideoId())
        assertNotNull("Next video has title", video.getTitle())
        assertNotNull("Next video has author name", video.getAuthor())
        assertNotNull("Next video has thumbnails", video.getThumbnails())

        if (isPlaylist) {
            assertNotNull("Next video has playlist id", video.getPlaylistId())
            assertTrue("Next video has playlist index", video.getPlaylistItemIndex() >= 0)
        }
    }

    private fun checkPlaylist(playlist: Playlist?) {
        assertNotNull("Playlist not empty", playlist)

        val item = playlist!!
        assertNotNull("Playlist has playlist id", item.getPlaylistId())
        assertTrue("Playlist has playlist index", item.getPlaylistIndex() >= 0)
        assertNotNull("Playlist has title", item.getTitle())
        assertTrue("Playlist has author name", item.getTotalVideos() > 0)
    }
}
