package com.campsite1191.cove.manager

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val PLAYLIST_ID = "PLtest"

/**
 * Search inside a playlist (#156): YouTube has none, the playlist is read whole and its videos are matched by their title and
 * their channel's name
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlaylistSearchTest {
    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    @Test
    fun findsEachWordAnywhereInTheTitleOrTheChannel() {
        val playlist = playlist(
            item("v1", "Minecraft survival", "Builder"),
            item("v2", "Cooking pasta", "Chef Anna"),
            item("v3", "Minecraft cooking", "Chef Anna")
        )

        assertEquals(listOf("v1", "v3"), find(playlist, "craft"))
        assertEquals(listOf("v3"), find(playlist, "minecraft anna"))
        assertEquals(listOf("v2", "v3"), find(playlist, "ANNA"))
        assertEquals(emptyList<String>(), find(playlist, "craft pasta"))
    }

    @Test
    fun withoutCaseOrAccents() {
        val playlist = playlist(
            item("v1", "Café de Paris", "Baker"),
            item("v2", "Street food", "İstanbul Lezzetleri")
        )

        assertEquals(listOf("v1"), find(playlist, "cafe"))
        assertEquals(listOf("v1"), find(playlist, "CAFÉ"))
        assertEquals(listOf("v2"), find(playlist, "istanbul"))
    }

    /**
     * A word of the query is inside one word, never across two
     */
    @Test
    fun neverAcrossTwoWords() {
        val playlist = playlist(item("v1", "Mine craft", "Builder"))

        assertEquals(emptyList<String>(), find(playlist, "minecraft"))
        assertEquals(listOf("v1"), find(playlist, "mine craft"))
    }

    @Test
    fun aQueryWithoutWordsFindsNothing() {
        val playlist = playlist(item("v1", "Minecraft", "Builder"))

        assertEquals(emptyList<String>(), PlaylistSearch.getQueryWords(" !? - "))
        assertEquals(emptyList<String>(), PlaylistSearch.getQueryWords(null))
        assertEquals(emptyList<String>(), find(playlist, " !? - "))
        assertFalse(PlaylistSearch.matches("minecraft", emptyList()))
    }

    /**
     * The channel of the card, as the app reads it (see Video#getAuthor): not the handle that follows it on a TV card, and not
     * the view count or the age of its second line, which every card has
     */
    @Test
    fun theChannelIsTheCardsChannelOnly() {
        val tvCard = item("v1", "Race highlights", "FORMULA 1 • @Formula1")
        val deviceVideo = Video()
        deviceVideo.videoId = "v2"
        deviceVideo.playlistId = PLAYLIST_ID
        deviceVideo.title = "Pasta"
        // A video of a playlist kept on this device, saved before its channel was kept: the text it was saved with
        deviceVideo.secondTitle = "Chef • 260 views • 2 minutes ago"
        val playlist = playlist(tvCard, SimpleMediaItem.from(deviceVideo))

        assertEquals(listOf("v1"), find(playlist, "formula"))
        assertEquals(emptyList<String>(), find(playlist, "formula1"))
        assertEquals(listOf("v2"), find(playlist, "chef"))
        assertEquals(emptyList<String>(), find(playlist, "views"))
    }

    @Test
    fun mixesAndLikedMusicArentSearched() {
        assertNull(PlaylistSearch.getSearchablePlaylistId(withPlaylist("RDMM")))
        assertNull(PlaylistSearch.getSearchablePlaylistId(withPlaylist("RDdQw4w9WgXcQ")))
        assertNull(PlaylistSearch.getSearchablePlaylistId(withPlaylist(Video.PLAYLIST_LIKED_MUSIC)))
        assertNull(PlaylistSearch.getSearchablePlaylistId(withPlaylist(null)))
        assertNull(PlaylistSearch.getSearchablePlaylistId(null))

        assertEquals("PLabc", PlaylistSearch.getSearchablePlaylistId(withPlaylist("PLabc")))
        assertEquals("WL", PlaylistSearch.getSearchablePlaylistId(withPlaylist("WL")))

        // A card of the Playlists section: the playlist opened as a channel
        val card = Video()
        card.channelId = "VLPLabc"
        assertEquals("PLabc", PlaylistSearch.getSearchablePlaylistId(card))
    }

    /**
     * The results are in the group of the whole playlist: the next video is the playlist's (see SuggestionsController), not the
     * next result
     */
    @Test
    fun theResultsAreInTheWholePlaylist() {
        val playlist = playlist(
            item("v1", "Minecraft survival", "Builder"),
            item("v2", "Cooking pasta", "Chef"),
            item("v3", "Minecraft cooking", "Chef")
        )

        val found = playlist.find(PlaylistSearch.getQueryWords("minecraft"))

        assertEquals(listOf("v1", "v2", "v3"), ids(playlist.getGroup().videos))
        assertSame(playlist.getGroup(), found[0].getGroup())
        assertSame(playlist.getGroup(), found[1].getGroup())
        assertEquals(MediaGroup.TYPE_CHANNEL_UPLOADS, playlist.getGroup().getType())
    }

    @Test
    fun aRemovedVideoIsFoundNoMoreAndDoesntPlayNext() {
        val playlist = playlist(
            item("v1", "Minecraft survival", "Builder"),
            item("v2", "Cooking pasta", "Chef"),
            item("v3", "Minecraft cooking", "Chef")
        )

        playlist.remove("v1")

        assertEquals(listOf("v3"), find(playlist, "minecraft"))
        assertEquals(listOf("v2", "v3"), ids(playlist.getGroup().videos))
        assertEquals(2, playlist.size())
    }

    /**
     * A card without a video (e.g. a deleted one) has nothing to play
     */
    @Test
    fun cardsWithoutAVideoAreLeftOut() {
        val playlist = playlist(item(null, "Deleted video", null), item("v2", "Minecraft", "Builder"))

        assertEquals(1, playlist.size())
        assertEquals(emptyList<String>(), find(playlist, "deleted"))
        assertEquals(listOf("v2"), find(playlist, "minecraft"))
    }

    /**
     * The videos found, looked up before they're shown (see HiddenVideoResolver): their items in their order, in a group of the cards'
     * type, as the filters of its section read it. Without an item, a video has nothing to look up.
     */
    @Test
    fun theVideosFoundAreAGroupOfTheirItems() {
        val first = item("v1", "Minecraft survival", "Builder")
        val second = item("v2", "Minecraft cooking", "Chef")
        val withoutItem = Video()
        withoutItem.videoId = "v3"

        val group = PlaylistSearch.toMediaGroup(
            listOf(Video.from(first)!!, withoutItem, Video.from(second)!!),
            MediaGroup.TYPE_WATCH_LATER
        )

        assertEquals(MediaGroup.TYPE_WATCH_LATER, group.type)
        assertEquals(2, group.mediaItems!!.size)
        assertSame(first, group.mediaItems!![0])
        assertSame(second, group.mediaItems!![1])
    }

    private fun playlist(vararg items: MediaItem): PlaylistSearch.Videos {
        val group = YouTubeMediaGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)
        group.setMediaItems(items.toMutableList())

        return PlaylistSearch.Videos(group, "Test playlist")
    }

    private fun item(videoId: String?, title: String?, author: String?): MediaItem {
        val video = Video()
        video.videoId = videoId
        video.playlistId = PLAYLIST_ID
        video.title = title
        video.author = author

        return SimpleMediaItem.from(video)
    }

    private fun withPlaylist(playlistId: String?): Video {
        val video = Video()
        video.videoId = "v1"
        video.playlistId = playlistId

        return video
    }

    private fun find(playlist: PlaylistSearch.Videos, query: String?): List<String> =
        ids(playlist.find(PlaylistSearch.getQueryWords(query)))

    private fun ids(videos: List<Video>): List<String> {
        val result = ArrayList<String>()

        for (video in videos) {
            result.add(video.videoId!!)
        }

        return result
    }
}
