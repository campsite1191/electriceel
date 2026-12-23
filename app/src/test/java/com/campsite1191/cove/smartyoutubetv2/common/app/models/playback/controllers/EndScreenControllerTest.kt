package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.ui.EndScreenPlacement
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// A 20:42 video with cards over its last 20 s, as YouTube gives them (endMs about the media's end)
private const val DURATION_MS = 2_067_400L
private const val END_SCREEN_START_MS = 2_047_398L
private const val END_SCREEN_END_MS = 2_067_398L

/**
 * When the end screen cards show, which can be shown, what a click opens and where a card goes on the screen
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class EndScreenControllerTest {
    @Test
    fun noCardBeforeItsStart() {
        val video = TestItem.video("v1", END_SCREEN_START_MS, END_SCREEN_END_MS)

        assertTrue(EndScreenController.findShown(listOf(video), END_SCREEN_START_MS - 1, DURATION_MS).isEmpty())
        assertEquals(
            listOf(video),
            EndScreenController.findShown(listOf(video), END_SCREEN_START_MS, DURATION_MS)
        )
    }

    /**
     * Each card has its own time: one that ends before the end goes then, the others stay
     */
    @Test
    fun cardThatEndsEarlierGoes() {
        val early = TestItem.video("v1", END_SCREEN_START_MS, END_SCREEN_START_MS + 5_000)
        val toTheEnd = TestItem.video("v2", END_SCREEN_START_MS, END_SCREEN_END_MS)
        val items = listOf<EndScreenItem>(early, toTheEnd)

        assertEquals(items, EndScreenController.findShown(items, END_SCREEN_START_MS + 4_999, DURATION_MS))
        assertEquals(
            listOf(toTheEnd),
            EndScreenController.findShown(items, END_SCREEN_START_MS + 5_000, DURATION_MS)
        )
    }

    /**
     * The video ended and the playback mode pauses there: the cards that last to the end are still there, past their end time
     */
    @Test
    fun cardsToTheEndStayAfterTheVideoEnded() {
        val toTheEnd = TestItem.video("v1", END_SCREEN_START_MS, END_SCREEN_END_MS)

        assertEquals(
            listOf(toTheEnd),
            EndScreenController.findShown(listOf(toTheEnd), DURATION_MS, DURATION_MS)
        )
    }

    /**
     * Seeking back before the end screen: the cards go
     */
    @Test
    fun seekingBackHidesThem() {
        val toTheEnd = TestItem.video("v1", END_SCREEN_START_MS, END_SCREEN_END_MS)

        assertTrue(EndScreenController.findShown(listOf(toTheEnd), 60_000, DURATION_MS).isEmpty())
    }

    @Test
    fun cardsWithoutTargetPlaceOrTimeAreDropped() {
        val video = TestItem.video("v1", 0, 10_000)
        val noVideoId = TestItem.video(null, 0, 10_000)
        val unknownKind = TestItem.video("v2", 0, 10_000)
        unknownKind.type = -1
        val noWidth = TestItem.video("v3", 0, 10_000)
        noWidth.width = 0f
        val noAspect = TestItem.video("v4", 0, 10_000)
        noAspect.aspectRatio = 0f
        val noTime = TestItem.video("v5", -1, -1)
        val endsBeforeStart = TestItem.video("v6", 10_000, 5_000)
        val channel = TestItem.channel("UC1")
        val channelWithoutId = TestItem.channel(null)
        val link = TestItem.link("https://example.com/")
        val linkWithoutUrl = TestItem.link(null)
        val playlistPage = TestItem.playlist(null, "PL1")

        val result = EndScreenController.filterCards(
            listWithNull(
                video, noVideoId, unknownKind, noWidth, noAspect, noTime, endsBeforeStart, channel, channelWithoutId, link,
                linkWithoutUrl, playlistPage
            )
        )

        assertEquals(listOf<EndScreenItem>(video, channel, link, playlistPage), result)
        assertTrue(EndScreenController.filterCards(null).isEmpty())
    }

    @Test
    fun videoCardOpensAsASuggestion() {
        val video = EndScreenController.toVideo(TestItem.video("v1", 0, 10_000))!!

        assertEquals("v1", video.videoId)
        assertNull(video.playlistId)
        assertNull(video.channelId)
        assertEquals("Title", video.title)
        assertEquals("https://i.ytimg.com/vi/v1/sddefault.jpg", video.cardImageUrl)
    }

    /**
     * Its video plays in the playlist
     */
    @Test
    fun playlistCardPlaysInThePlaylist() {
        val video = EndScreenController.toVideo(TestItem.playlist("v1", "PL1"))!!

        assertEquals("v1", video.videoId)
        assertEquals("PL1", video.playlistId)
    }

    @Test
    fun channelCardOpensTheChannel() {
        val video = EndScreenController.toVideo(TestItem.channel("UC1"))!!

        assertEquals("UC1", video.channelId)
        assertNull(video.videoId)
        assertTrue(video.hasChannel())
    }

    /**
     * A link isn't a suggestion: it's shown as a QR code
     */
    @Test
    fun linkCardIsNoSuggestion() {
        assertNull(EndScreenController.toVideo(TestItem.link("https://example.com/")))
    }

    /**
     * On the whole 1080p screen, a card where YouTube's web player puts it
     */
    @Test
    fun placedOnTheFrame() {
        val video = TestItem.video("v1", 0, 10_000)
        video.left = 0.022807017f
        video.top = 0.52454501f
        video.width = 0.32280701f
        video.aspectRatio = 1.7777778f

        assertArrayEquals(
            intArrayOf(44, 567, 44 + 620, 567 + 349),
            EndScreenPlacement.place(video, 0, 0, 1920, 1080)
        )
    }

    /**
     * The frame is smaller than the screen and moved (e.g. next to a dialog): so is the card
     */
    @Test
    fun placedOnAMovedFrame() {
        val channel = TestItem.channel("UC1")
        channel.left = 0.5f
        channel.top = 0.25f
        channel.width = 0.1f
        channel.aspectRatio = 1f

        assertArrayEquals(
            intArrayOf(100 + 480, 50 + 135, 100 + 480 + 96, 50 + 135 + 96),
            EndScreenPlacement.place(channel, 100, 50, 960, 540)
        )
    }

    private class TestItem : EndScreenItem {
        override var type: Int = 0
        override var videoId: String? = null
        override var playlistId: String? = null
        override var channelId: String? = null
        override var url: String? = null
        override var left: Float = 0.1f
        override var top: Float = 0.1f
        override var width: Float = 0.3f
        override var aspectRatio: Float = 1.7777778f
        override var startMs: Long = 0
        override var endMs: Long = 0

        override val title: String? get() = "Title"
        override val metadata: String? get() = null
        override val badge: String? get() = null
        override val imageUrl: String? get() = "https://i.ytimg.com/vi/$videoId/sddefault.jpg"
        override val isSubscribe: Boolean get() = false

        companion object {
            fun video(videoId: String?, startMs: Long, endMs: Long): TestItem = TestItem().apply {
                type = EndScreenItem.TYPE_VIDEO
                this.videoId = videoId
                this.startMs = startMs
                this.endMs = endMs
            }

            fun playlist(videoId: String?, playlistId: String?): TestItem = video(videoId, 0, 10_000).apply {
                type = EndScreenItem.TYPE_PLAYLIST
                this.playlistId = playlistId
            }

            fun channel(channelId: String?): TestItem = video(null, 0, 10_000).apply {
                type = EndScreenItem.TYPE_CHANNEL
                this.channelId = channelId
                aspectRatio = 1f
            }

            fun link(url: String?): TestItem = video(null, 0, 10_000).apply {
                type = EndScreenItem.TYPE_LINK
                this.url = url
                aspectRatio = 1f
            }
        }
    }
}

/**
 * A list of cards that keeps a null one, as YouTube's lists can have: [List] of a non-null type has none at run time.
 */
@Suppress("UNCHECKED_CAST")
private fun listWithNull(vararg items: EndScreenItem?): List<EndScreenItem> = items.toList() as List<EndScreenItem>
