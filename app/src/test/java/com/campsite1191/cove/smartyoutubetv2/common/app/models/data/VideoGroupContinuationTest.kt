package com.campsite1191.cove.model

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * The button at the end of the rows of Home is a channel without an image. A row left with it alone is empty: it isn't shown
 * (see MultipleRowsFragment#update).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupContinuationTest {
    @Test
    fun rowWithTheContinuationButtonOnlyIsEmpty() {
        assertTrue(row(MediaGroup.TYPE_HOME, createContinuation()).isEmpty())
    }

    @Test
    fun rowWithAVideoBeforeTheContinuationButtonIsNotEmpty() {
        assertFalse(row(MediaGroup.TYPE_HOME, createVideo(), createContinuation()).isEmpty())
    }

    /**
     * Gaming and the other sections loaded by the same API as Home
     */
    @Test
    fun continuationButtonOfAHomeLikeSectionIsEmptyToo() {
        assertTrue(row(MediaGroup.TYPE_GAMING, createContinuation()).isEmpty())
    }

    /**
     * Elsewhere a channel without an avatar is still a channel
     */
    @Test
    fun channelWithoutAnImageOutsideHomeIsNotEmpty() {
        assertFalse(row(MediaGroup.TYPE_SUBSCRIPTIONS, createContinuation()).isEmpty())
    }

    @Test
    fun channelWithAnImageIsNotEmpty() {
        val channel = createContinuation()
        channel.cardImageUrl = "https://yt3.ggpht.com/avatar=s240"

        assertFalse(row(MediaGroup.TYPE_HOME, channel).isEmpty())
    }

    private fun row(sectionId: Int, vararg videos: Video): VideoGroup =
        VideoGroup.from(videos.toList(), BrowseSection(sectionId, "Section", BrowseSection.TYPE_ROW, 0))

    private fun createVideo(): Video {
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "video1"
        video.title = "Video"
        video.cardImageUrl = "https://i.ytimg.com/vi/video1/hqdefault.jpg"
        return video
    }

    companion object {
        /**
         * A channel id and a title, no image
         */
        @JvmStatic
        fun createContinuation(): Video {
            val continuation = Video()
            continuation.itemType = MediaItem.TYPE_CHANNEL
            continuation.channelId = "FEwhat_to_watch"
            continuation.title = "More"
            return continuation
        }
    }
}
