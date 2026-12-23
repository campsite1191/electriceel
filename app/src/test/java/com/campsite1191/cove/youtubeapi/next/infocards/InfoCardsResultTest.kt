package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.TestJson
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The info cards of a web watch next response (see InfoCardsResult#getCards), from responses trimmed to them: the teasers with their
 * times, the cards they open in the description, and the panels and items around them that hold no card
 */
@RunWith(RobolectricTestRunner::class)
class InfoCardsResultTest {
    companion object {
        // 2yQh-pIEdsw: a video and a channel
        private const val VIDEO_AND_CHANNEL = "next/infocards/2026.11.16_video_and_channel.json"

        // jHT4iHJxzOI: a video, two links and a video without a teaser
        private const val VIDEOS_AND_LINKS = "next/infocards/2026.11.16_videos_and_links.json"
    }

    @Test
    fun everyCardIsReadInOrder() {
        val cards = readFixture(VIDEOS_AND_LINKS).getCards()

        assertEquals(4, cards.size)
        assertEquals(InfoCardItem.TYPE_VIDEO, cards[0].type)
        assertEquals(InfoCardItem.TYPE_LINK, cards[1].type)
        assertEquals(InfoCardItem.TYPE_LINK, cards[2].type)
        assertEquals(InfoCardItem.TYPE_VIDEO, cards[3].type)
    }

    /**
     * A teaser gets the card in the same position: its own times, the card's target
     */
    @Test
    fun teaserPairsWithTheCardInItsPosition() {
        val cards = readFixture(VIDEOS_AND_LINKS).getCards()

        assertEquals("SUPPORT GN", cards[1].teaser)
        assertEquals("GamersNexus Official Store", cards[1].title)
        assertEquals(464005, cards[1].startMs)
        assertEquals("Support us on Patreon", cards[2].teaser)
        assertEquals("Get more from GamersNexus on Patreon", cards[2].title)
        assertEquals(2261929, cards[2].startMs)
    }

    @Test
    fun videoCard() {
        val video = readFixture(VIDEO_AND_CHANNEL).getCards()[0]

        assertEquals(InfoCardItem.TYPE_VIDEO, video.type)
        assertEquals("sZcczm1cq1U", video.videoId)
        assertNull(video.playlistId)
        assertNull(video.channelId)
        assertNull(video.url)
        assertEquals("The Switch 2 Hack That Shouldn’t Have Worked", video.teaser)
        assertEquals("The Switch 2 Hack That Shouldn’t Have Worked", video.title)
        assertEquals("by Better Gaming", video.metadata)
        assertEquals("23:32", video.badge)
        assertEquals(154878, video.startMs)
        assertEquals(6000, video.teaserDurationMs)
    }

    /**
     * Its end is "0": it stays to the end
     */
    @Test
    fun cardWithoutAnEndStaysToTheEnd() {
        assertEquals(-1, readFixture(VIDEO_AND_CHANNEL).getCards()[0].endMs)
    }

    /**
     * The largest of the small images, on the avatar host that isn't blocked (see YouTubeHelper#avatarBlockFix)
     */
    @Test
    fun imageIsTheLargest() {
        assertEquals(
            "https://yt4.ggpht.com/proxy/JwTp3S_0ixHcnb5JrWaVVa9HfjzOwI3j4euBvxN5JNFn8YeV9gQtRL826ItF6gOTCMH5kOhpByvJtPJCGrBx82r7oUOk=s224-w224-h128-nd",
            readFixture(VIDEO_AND_CHANNEL).getCards()[0].imageUrl
        )
    }

    /**
     * Its teaser says something else than its name
     */
    @Test
    fun channelCard() {
        val channel = readFixture(VIDEO_AND_CHANNEL).getCards()[1]

        assertEquals(InfoCardItem.TYPE_CHANNEL, channel.type)
        assertEquals("UCWMZ8UwScunBu0ZYRIwPDkw", channel.channelId)
        assertNull(channel.videoId)
        assertNull(channel.playlistId)
        assertEquals("Like + Subscribe!", channel.teaser)
        assertEquals("Better Gaming", channel.title)
        assertEquals("48.2K subscribers", channel.metadata)
        assertNull(channel.badge)
        assertEquals(199648, channel.startMs)
    }

    /**
     * The site itself, not YouTube's redirect page
     */
    @Test
    fun linkCardGoesToTheSite() {
        val link = readFixture(VIDEOS_AND_LINKS).getCards()[1]

        assertEquals("https://store.gamersnexus.net/", link.url)
        assertEquals("Visit the store!", link.metadata)
        assertNull(link.videoId)
        assertNull(link.channelId)
        assertNull(link.badge)
        assertEquals("https://i.ytimg.com/an/jHT4iHJxzOI/10074445074185957738_hq.jpg?v=6af8c118", link.imageUrl)
    }

    /**
     * A card in the list without a teaser: it never shows over the video
     */
    @Test
    fun cardWithoutTeaser() {
        val video = readFixture(VIDEOS_AND_LINKS).getCards()[3]

        assertEquals("sJidlu3pPb4", video.videoId)
        assertEquals(0, video.startMs)
        assertEquals(0, video.teaserDurationMs)
    }

    /**
     * Another teaser (here the corrections of the video, as the web player response has it) opens no card of the description: the
     * ones after it still pair up with their cards
     */
    @Test
    fun teaserOfAnotherKindIsSkipped() {
        val result = read(
            "{\"cards\": {\"cardCollectionRenderer\": {\"cards\": [" +
                correctionsTeaser() +
                "," + teaser("Watch this", "1000") +
                "]}}," + panel(videoCard("v1")) + "}"
        )

        val cards = result.getCards()

        assertEquals(1, cards.size)
        assertEquals("Watch this", cards[0].teaser)
        assertEquals("v1", cards[0].videoId)
        assertEquals(1000, cards[0].startMs)
    }

    /**
     * A card of a kind this doesn't read still takes its place: the next teaser gets the next card, not that one
     */
    @Test
    fun cardOfAnUnknownKindKeepsItsPlace() {
        val result = read(
            "{\"cards\": {\"cardCollectionRenderer\": {\"cards\": [" +
                teaser("Unknown", "1000") + "," + teaser("Known", "2000") +
                "]}}," + panel(
                    "{\"compactInfocardRenderer\": {\"content\": {\"someNewLockupRenderer\": {\"title\": {\"simpleText\": \"X\"}}}," +
                        " \"trackingParams\": \"T\"}}," + videoCard("v2")
                ) + "}"
        )

        val cards = result.getCards()

        assertEquals(2, cards.size)
        assertEquals(-1, cards[0].type)
        assertNull(cards[0].title)
        assertEquals("Known", cards[1].teaser)
        assertEquals("v2", cards[1].videoId)
    }

    /**
     * More teasers than cards: none rather than cards that open the wrong thing
     */
    @Test
    fun teasersThatDontAddUpGiveNone() {
        val result = read(
            "{\"cards\": {\"cardCollectionRenderer\": {\"cards\": [" +
                teaser("One", "1000") + "," + teaser("Two", "2000") +
                "]}}," + panel(videoCard("v1")) + "}"
        )

        assertTrue(result.getCards().isEmpty())
    }

    /**
     * Teasers without a description to open (e.g. a response without its panels): none
     */
    @Test
    fun teasersWithoutCardsGiveNone() {
        val result = read("{\"cards\": {\"cardCollectionRenderer\": {\"cards\": [" + teaser("One", "1000") + "]}}}")

        assertNotNull(result)
        assertTrue(result.getCards().isEmpty())
    }

    private fun teaser(message: String, startMs: String): String {
        return "{\"cardRenderer\": {\"teaser\": {\"simpleCardTeaserRenderer\": {\"message\": {\"simpleText\": \"" + message + "\"}," +
            " \"onTapCommand\": {\"showEngagementPanelEndpoint\": {\"engagementPanelExtras\": {\"sectionListEngagementPanelExtras\":" +
            " {\"scrollToItemSectionIdentifier\": \"infocards-item-section\"}}}}}}," +
            " \"cueRanges\": [{\"startCardActiveMs\": \"" + startMs + "\", \"endCardActiveMs\": \"0\", \"teaserDurationMs\": \"6000\"}]," +
            " \"trackingParams\": \"T\"}}"
    }

    private fun correctionsTeaser(): String {
        return "{\"cardRenderer\": {\"teaser\": {\"simpleCardTeaserRenderer\": {\"message\": {\"simpleText\": \"View corrections\"}," +
            " \"onTapCommand\": {\"changeEngagementPanelVisibilityAction\": {\"targetId\": \"engagement-panel-error-corrections\"}}}}," +
            " \"cueRanges\": [{\"startCardActiveMs\": \"0\", \"endCardActiveMs\": \"5000\", \"teaserDurationMs\": \"6000\"}]," +
            " \"trackingParams\": \"T\"}}"
    }

    private fun videoCard(videoId: String): String {
        return "{\"compactInfocardRenderer\": {\"content\": {\"structuredDescriptionVideoLockupRenderer\": {\"title\": {\"simpleText\": \"Title\"}," +
            " \"navigationEndpoint\": {\"watchEndpoint\": {\"videoId\": \"" + videoId + "\"}}}}, \"trackingParams\": \"T\"}}"
    }

    private fun panel(infocards: String): String {
        return "\"engagementPanels\": [{\"engagementPanelSectionListRenderer\": {\"content\": {\"structuredDescriptionContentRenderer\":" +
            " {\"items\": [{\"videoDescriptionInfocardsSectionRenderer\": {\"infocards\": [" + infocards + "]}}]}}}}]"
    }

    private fun readFixture(fixture: String): InfoCardsResult {
        val stream = javaClass.classLoader.getResourceAsStream(fixture)
        assertNotNull(fixture, stream)
        val result = TestJson.read(InfoCardsResult::class.java, stream!!)
        assertNotNull(fixture, result)

        return result
    }

    private fun read(json: String): InfoCardsResult {
        return TestJson.readJson(InfoCardsResult::class.java, json)
    }
}
