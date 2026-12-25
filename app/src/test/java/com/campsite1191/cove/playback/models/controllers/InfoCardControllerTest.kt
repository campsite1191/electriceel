package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// As YouTube gives them: 2:34.878 in, a teaser of 6 s, no end
private const val START_MS = 154_878L
private const val TEASER_MS = 6_000L
private val SHOW_MS = InfoCardController.SHOW_MS

/**
 * When an info card's teaser shows, which cards can be shown, and what a click opens
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class InfoCardControllerTest {
    @Test
    fun teaserShowsWhenPlaybackReachesTheCard() {
        val items = listOf<InfoCardItem>(TestItem.video("v1", START_MS))
        val timer = InfoCardController.TeaserTimer()

        assertNull(timer.update(items, START_MS - 1, 0, true))
        assertSame(items[0], timer.update(items, START_MS, 500, true))
    }

    /**
     * Five seconds of real time at 1x, as long at 2x (where YouTube's 6 s of video would last 3 s)
     */
    @Test
    fun staysFiveSecondsAtAnySpeed() {
        val items = listOf<InfoCardItem>(TestItem.video("v1", START_MS))
        val normal = InfoCardController.TeaserTimer()
        val twice = InfoCardController.TeaserTimer()

        assertSame(items[0], normal.update(items, START_MS, 0, true))
        assertSame(items[0], normal.update(items, START_MS + SHOW_MS - 1, SHOW_MS - 1, true))
        assertNull(normal.update(items, START_MS + SHOW_MS, SHOW_MS, true))

        assertSame(items[0], twice.update(items, START_MS, 0, true))
        assertSame(items[0], twice.update(items, START_MS + 2 * (SHOW_MS - 1), SHOW_MS - 1, true))
        assertNull(twice.update(items, START_MS + 2 * SHOW_MS, SHOW_MS, true))
    }

    /**
     * The card comes while the controls are up (on the Shield they stay about 7 s after a seek): its five seconds start once they're
     * gone, rather than running out behind them
     */
    @Test
    fun timeUnderTheControlsDoesntCount() {
        val items = listOf<InfoCardItem>(TestItem.video("v1", START_MS))
        val timer = InfoCardController.TeaserTimer()

        assertSame(items[0], timer.update(items, START_MS, 0, false))
        assertSame(items[0], timer.update(items, START_MS + 7_000, 7_000, false))
        assertSame(items[0], timer.update(items, START_MS + 7_500, 7_500, true))
        assertSame(items[0], timer.update(items, START_MS + 7_000 + SHOW_MS - 1, 7_000 + SHOW_MS - 1, true))
        assertNull(timer.update(items, START_MS + 7_000 + SHOW_MS, 7_000 + SHOW_MS, true))
    }

    /**
     * Paused on the card: its time is up all the same, and it doesn't come back while the video stays there
     */
    @Test
    fun notBackWhilePausedOnIt() {
        val items = listOf<InfoCardItem>(TestItem.video("v1", START_MS))
        val timer = InfoCardController.TeaserTimer()

        assertSame(items[0], timer.update(items, START_MS + 1_000, 0, true))
        assertNull(timer.update(items, START_MS + 1_000, SHOW_MS, true))
        assertNull(timer.update(items, START_MS + 1_000, 60_000, true))
    }

    /**
     * Seeking back before the card: its teaser goes at once, and shows again when played into
     */
    @Test
    fun seekingBackHidesItTillPlayedIntoAgain() {
        val items = listOf<InfoCardItem>(TestItem.video("v1", START_MS))
        val timer = InfoCardController.TeaserTimer()

        assertSame(items[0], timer.update(items, START_MS, 0, true))
        assertNull(timer.update(items, 60_000, 1_000, true))
        assertSame(items[0], timer.update(items, START_MS, 2_000, true))
        assertSame(items[0], timer.update(items, START_MS + 1_000, 2_000 + SHOW_MS - 1, true))
    }

    /**
     * A card that ends before the teaser's time is up: the teaser goes then
     */
    @Test
    fun teaserGoesAtTheCardsEnd() {
        val item = TestItem.video("v1", START_MS)
        item.endMs = START_MS + 2_000
        val items = listOf<InfoCardItem>(item)
        val timer = InfoCardController.TeaserTimer()

        assertSame(item, timer.update(items, START_MS, 0, true))
        assertSame(item, timer.update(items, START_MS + 1_999, 1_999, true))
        assertNull(timer.update(items, START_MS + 2_000, 2_000, true))
    }

    /**
     * The next card's teaser takes over from the one on the screen, for its own five seconds (YouTube gives them in no order)
     */
    @Test
    fun nextCardTakesOver() {
        val later = TestItem.video("v2", START_MS + 3_000)
        val earlier = TestItem.video("v1", START_MS)
        val items = listOf<InfoCardItem>(later, earlier)
        val timer = InfoCardController.TeaserTimer()

        assertSame(earlier, timer.update(items, START_MS, 0, true))
        assertSame(earlier, timer.update(items, START_MS + 2_999, 2_999, true))
        assertSame(later, timer.update(items, START_MS + 3_000, 3_000, true))
        assertSame(later, timer.update(items, START_MS + 3_000 + SHOW_MS - 1, 3_000 + SHOW_MS - 1, true))
        assertNull(timer.update(items, START_MS + 3_000 + SHOW_MS, 3_000 + SHOW_MS, true))
    }

    /**
     * A seek to where two teasers are due: the one that started last, which the other doesn't then replace
     */
    @Test
    fun ofTwoAtOnceTheLaterOne() {
        val later = TestItem.video("v2", START_MS + 3_000)
        val earlier = TestItem.video("v1", START_MS)
        val items = listOf<InfoCardItem>(earlier, later)
        val timer = InfoCardController.TeaserTimer()

        assertSame(later, timer.update(items, START_MS + 3_500, 0, true))
        assertSame(later, timer.update(items, START_MS + 4_000, 500, true))
        assertNull(timer.update(items, START_MS + 3_500 + SHOW_MS, SHOW_MS, true))
    }

    @Test
    fun cardsWithoutTargetOrTeaserAreDropped() {
        val video = TestItem.video("v1", START_MS)
        val noVideoId = TestItem.video(null, START_MS)
        val unknownKind = TestItem.video("v2", START_MS)
        unknownKind.type = -1
        val noTime = TestItem.video("v3", -1)
        // In YouTube's list without a teaser: it never shows over the video
        val noTeaser = TestItem.video("v4", 0)
        noTeaser.teaserDurationMs = 0
        val channel = TestItem.channel("UC1")
        val channelWithoutId = TestItem.channel(null)
        val link = TestItem.link("https://example.com/")
        val linkWithoutUrl = TestItem.link(null)
        val playlistPage = TestItem.playlist(null, "PL1")

        val result = InfoCardController.filterCards(
            listWithNull(
                video, noVideoId, unknownKind, noTime, noTeaser, channel, channelWithoutId, link, linkWithoutUrl,
                playlistPage
            )
        )

        assertEquals(listOf<InfoCardItem>(video, channel, link, playlistPage), result)
        assertTrue(InfoCardController.filterCards(null).isEmpty())
    }

    @Test
    fun videoCardOpensAsASuggestion() {
        val video = InfoCardController.toVideo(TestItem.video("v1", START_MS))!!

        assertEquals("v1", video.videoId)
        assertNull(video.playlistId)
        assertNull(video.channelId)
        assertEquals("Title", video.title)
        assertEquals("https://i.ytimg.com/vi/v1/mqdefault.jpg", video.cardImageUrl)
    }

    /**
     * Its video plays in the playlist
     */
    @Test
    fun playlistCardPlaysInThePlaylist() {
        val video = InfoCardController.toVideo(TestItem.playlist("v1", "PL1"))!!

        assertEquals("v1", video.videoId)
        assertEquals("PL1", video.playlistId)
    }

    @Test
    fun channelCardOpensTheChannel() {
        val video = InfoCardController.toVideo(TestItem.channel("UC1"))!!

        assertEquals("UC1", video.channelId)
        assertNull(video.videoId)
        assertTrue(video.hasChannel())
    }

    /**
     * A link isn't a suggestion: it's shown as a QR code
     */
    @Test
    fun linkCardIsNoSuggestion() {
        assertNull(InfoCardController.toVideo(TestItem.link("https://example.com/")))
    }

    private class TestItem : InfoCardItem {
        override var type: Int = 0
        override var videoId: String? = null
        override var playlistId: String? = null
        override var channelId: String? = null
        override var url: String? = null
        override var startMs: Long = 0
        override var endMs: Long = -1
        override var teaserDurationMs: Long = TEASER_MS

        override val teaser: String? get() = "Teaser"
        override val title: String? get() = "Title"
        override val metadata: String? get() = null
        override val badge: String? get() = null
        override val imageUrl: String? get() = videoId?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" }

        companion object {
            fun video(videoId: String?, startMs: Long): TestItem = TestItem().apply {
                type = InfoCardItem.TYPE_VIDEO
                this.videoId = videoId
                this.startMs = startMs
            }

            fun playlist(videoId: String?, playlistId: String?): TestItem = video(videoId, START_MS).apply {
                type = InfoCardItem.TYPE_PLAYLIST
                this.playlistId = playlistId
            }

            fun channel(channelId: String?): TestItem = video(null, START_MS).apply {
                type = InfoCardItem.TYPE_CHANNEL
                this.channelId = channelId
            }

            fun link(url: String?): TestItem = video(null, START_MS).apply {
                type = InfoCardItem.TYPE_LINK
                this.url = url
            }
        }
    }
}

/**
 * A list of cards that keeps a null one, as YouTube's lists can have: [List] of a non-null type has none at run time.
 */
@Suppress("UNCHECKED_CAST")
private fun <T> listWithNull(vararg items: T?): List<T> = items.toList() as List<T>
