package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.TestJson
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItemFormatInfo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The end screen cards of a player response (see VideoInfo#getEndScreen), from a web response trimmed to them
 */
@RunWith(RobolectricTestRunner::class)
class EndScreenElementTest {
    @Test
    fun everyCardIsReadInOrder() {
        val cards = readFixture().getEndScreen()

        assertNotNull(cards)
        assertEquals(5, cards!!.size)
        assertEquals(EndScreenItem.TYPE_CHANNEL, cards[0].type)
        assertEquals(EndScreenItem.TYPE_VIDEO, cards[1].type)
        assertEquals(EndScreenItem.TYPE_LINK, cards[2].type)
        assertEquals(EndScreenItem.TYPE_PLAYLIST, cards[3].type)
        assertEquals(EndScreenItem.TYPE_PLAYLIST, cards[4].type)
    }

    @Test
    fun videoCard() {
        val video = readFixture().getEndScreen()!![1]

        assertEquals("CTUqmUHvd2Y", video.videoId)
        assertNull(video.playlistId)
        assertNull(video.channelId)
        assertNull(video.url)
        assertEquals("We analysed 3 years worth of Polymarket trades. Here's what we found.", video.title)
        assertEquals("466,346 views", video.metadata)
        assertEquals("36:54", video.badge)
        assertFalse(video.isSubscribe)
        assertEquals(0.022807017f, video.left, 0f)
        assertEquals(0.52454501f, video.top, 0f)
        assertEquals(0.32280701f, video.width, 0f)
        assertEquals(1.7777778f, video.aspectRatio, 0f)
        assertEquals(2047398L, video.startMs)
        assertEquals(2067398L, video.endMs)
    }

    /**
     * The smallest image wide enough for a card on a 1080p screen (640 px), not the 4 times larger one
     */
    @Test
    fun imageIsTheSmallestWideEnough() {
        assertEquals("https://i.ytimg.com/vi/CTUqmUHvd2Y/sddefault.jpg", readFixture().getEndScreen()!![1].imageUrl)
    }

    /**
     * None is that wide: the largest. The url without a scheme gets one, on the avatar host that isn't blocked (see
     * YouTubeHelper#avatarBlockFix).
     */
    @Test
    fun channelCard() {
        val channel = readFixture().getEndScreen()!![0]

        assertEquals("UCHnyfMqiRRG1u-2MsSQLbXA", channel.channelId)
        assertNull(channel.videoId)
        assertNull(channel.playlistId)
        assertTrue(channel.isSubscribe)
        assertEquals("Veritasium", channel.title)
        assertNull(channel.badge)
        assertEquals(1f, channel.aspectRatio, 0f)
        assertEquals("https://yt4.ggpht.com/channel=s400-c-k-c0x00ffffff-no-rj", channel.imageUrl)
    }

    /**
     * The site itself, not YouTube's redirect page
     */
    @Test
    fun linkCardGoesToTheSite() {
        val link = readFixture().getEndScreen()!![2]

        assertEquals("https://elementsoftruth.game/", link.url)
        assertEquals("elementsoftruth.game", link.metadata)
        assertNull(link.videoId)
        assertNull(link.channelId)
        assertNull(link.badge)
    }

    @Test
    fun playlistCardPlaysItsVideoInThePlaylist() {
        val playlist = readFixture().getEndScreen()!![3]

        assertEquals("rlI0ucCfCMs", playlist.videoId)
        assertEquals("PLHI1ZlIXQzpFLRE-4WmqJjPykZ8-p968u", playlist.playlistId)
        assertEquals("104 videos", playlist.badge)
        assertEquals("Best of the year", playlist.title)
        assertEquals(2052398L, playlist.startMs)
        assertEquals(2062398L, playlist.endMs)
    }

    /**
     * A playlist page ("VL" + its id) is a playlist, not a channel
     */
    @Test
    fun playlistPageCard() {
        val playlist = readFixture().getEndScreen()!![4]

        assertEquals("PLHI1ZlIXQzpFLRE-4WmqJjPykZ8-p968u", playlist.playlistId)
        assertNull(playlist.videoId)
        assertNull(playlist.channelId)
    }

    @Test
    fun formatInfoKeepsTheCards() {
        val cards = YouTubeMediaItemFormatInfo.from(readFixture())!!.endScreen

        assertNotNull(cards)
        assertEquals(5, cards!!.size)
        assertEquals("CTUqmUHvd2Y", cards[1].videoId)
    }

    /**
     * A web client sends the end screen whenever the video has one: its response without one means none
     */
    @Test
    fun webResponseWithoutEndScreenHasNone() {
        val info = read("{\"playabilityStatus\": {\"status\": \"OK\"}}")
        info.setClient(AppClient.WEB)

        val cards = info.getEndScreen()

        assertNotNull(cards)
        assertTrue(cards!!.isEmpty())
        assertTrue(YouTubeMediaItemFormatInfo.from(info)!!.endScreen!!.isEmpty())
    }

    /**
     * The TV client sends it too whenever the video has one: its response without one means none, no request to the web client
     */
    @Test
    fun tvResponseWithoutEndScreenHasNone() {
        val info = read("{\"playabilityStatus\": {\"status\": \"OK\"}}")
        info.setClient(AppClient.TV)

        val cards = info.getEndScreen()

        assertNotNull(cards)
        assertTrue(cards!!.isEmpty())
    }

    /**
     * Another client's response without one tells nothing: it's asked of the web client
     */
    @Test
    fun otherResponseWithoutEndScreenTellsNothing() {
        val info = read("{\"playabilityStatus\": {\"status\": \"OK\"}}")
        info.setClient(AppClient.VISIONOS)

        assertNull(info.getEndScreen())
        assertNull(YouTubeMediaItemFormatInfo.from(info)!!.endScreen)
    }

    /**
     * An end screen without cards is none, whatever the client
     */
    @Test
    fun endScreenWithoutCardsHasNone() {
        val info = read("{\"endscreen\": {\"endscreenRenderer\": {\"startMs\": \"1000\"}}}")
        info.setClient(AppClient.TV)

        val cards = info.getEndScreen()

        assertNotNull(cards)
        assertTrue(cards!!.isEmpty())
    }

    @Test
    fun redirectUnwrapping() {
        assertEquals("https://example.com/a b", EndScreenElement.unwrapRedirect(
            "https://www.youtube.com/redirect?event=endscreen&q=https%3A%2F%2Fexample.com%2Fa+b&redir_token=TOKEN"))
        // Not a redirect: as it is
        assertEquals("https://example.com/?q=x", EndScreenElement.unwrapRedirect("https://example.com/?q=x"))
        // No target: as it is
        assertEquals("https://www.youtube.com/redirect?event=endscreen", EndScreenElement.unwrapRedirect("https://www.youtube.com/redirect?event=endscreen"))
        // Broken escape: as it is
        assertEquals("https://www.youtube.com/redirect?q=%zz", EndScreenElement.unwrapRedirect("https://www.youtube.com/redirect?q=%zz"))
        assertNull(EndScreenElement.unwrapRedirect(null))
    }

    private fun readFixture(): VideoInfo {
        val stream = javaClass.classLoader!!.getResourceAsStream(FIXTURE)
        assertNotNull(FIXTURE, stream)
        return TestJson.read(VideoInfo::class.java, stream!!)
    }

    private companion object {
        private const val FIXTURE = "video_info/endscreen.json"

        private fun read(json: String): VideoInfo = TestJson.readJson(VideoInfo::class.java, json)
    }
}
