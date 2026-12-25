package com.campsite1191.cove.manager

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Search inside History (#187) or Subscriptions: the section read a page at a time, its videos matched by their title and their channel's
 * name, as a playlist's are (see PlaylistSearchTest)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SectionSearchTest {
    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    /**
     * The short of the report: YouTube's search of History left it out for "blue"
     */
    @Test
    fun findsEveryVideoWithTheWordInItsTitle() {
        val history = SectionSearch()
        history.addPage(
            page(
                "next",
                item("v1", "Testing Illegal Blue Lasers", "styropyro", false),
                item("v2", "Many pro mechanics don't know this.", "High Performance Academy", false),
                item("s1", "Blue V7", "Nathan Grennan", true)
            )
        )

        assertEquals(listOf("v1", "s1"), find(history, "blue", 0))
    }

    @Test
    fun readsHistoryAPageAtATimeTillItsLastPage() {
        val history = SectionSearch()
        val first = page("next", item("v1", "Minecraft survival", "Builder", false))
        val last = page(null, item("v2", "Minecraft cooking", "Chef Anna", false))

        assertNull(history.lastPageValue)
        assertFalse(history.isComplete())

        history.addPage(first)

        assertSame(first, history.lastPageValue)
        assertFalse(history.isComplete())

        val from = history.size()
        history.addPage(last)

        assertSame(last, history.lastPageValue)
        assertTrue(history.isComplete())
        // The page just read alone, then all of it
        assertEquals(listOf("v2"), find(history, "minecraft", from))
        assertEquals(listOf("v1", "v2"), find(history, "minecraft", 0))
    }

    /**
     * Every word of the query, anywhere in the title or the channel, without case or accents (see PlaylistSearch)
     */
    @Test
    fun matchesAsThePlaylistSearch() {
        val history = SectionSearch()
        history.addPage(
            page(
                null,
                item("v1", "Café de Paris", "Baker", false),
                item("v2", "Minecraft cooking", "Chef Anna", false)
            )
        )

        assertEquals(listOf("v1"), find(history, "CAFE"))
        assertEquals(listOf("v2"), find(history, "craft anna"))
        assertEquals(emptyList<String>(), find(history, "craft paris"))
    }

    @Test
    fun aCardWithoutAVideoIsLeftOut() {
        val history = SectionSearch()
        history.addPage(page(null, item(null, "Minecraft deleted", "Builder", false), item("v2", "Minecraft", "Builder", false)))

        assertEquals(1, history.size())
        assertEquals(listOf("v2"), find(history, "minecraft"))
    }

    /**
     * As everything tells them (see YouTubeHelper.isShort): by their tile, or by how they look (here the thumbnail of a short)
     */
    @Test
    fun marksTheShortsAsEverythingDoes() {
        val history = SectionSearch()
        val byThumbnail = video("s2", "Minecraft trees", "Builder")
        byThumbnail.cardImageUrl = "https://i.ytimg.com/vi/s2/oardefault.jpg?sqp=-oaymwEmCIAFEOAD8quKqQMa8AEB-AHOBYAC"
        history.addPage(
            page(
                null,
                item("v1", "Minecraft survival", "Builder", false),
                item("s1", "Minecraft houses", "Builder", true),
                SimpleMediaItem.from(byThumbnail)
            )
        )

        val found = history.find(PlaylistSearch.getQueryWords("minecraft"), 0)

        assertFalse(found[0].isShorts)
        assertTrue(found[1].isShorts)
        assertTrue(found[2].isShorts)
    }

    /**
     * Subscriptions tells its shorts as History does: one rule everywhere (see YouTubeHelper.isShort), a short that only looks like one
     * too
     */
    @Test
    fun subscriptionsMarksTheShortsAsHistoryDoes() {
        val subscriptions = SectionSearch()
        val byThumbnail = video("s2", "Minecraft trees", "Builder")
        byThumbnail.cardImageUrl = "https://i.ytimg.com/vi/s2/oardefault.jpg?sqp=-oaymwEmCIAFEOAD8quKqQMa8AEB-AHOBYAC"
        subscriptions.addPage(
            page(
                null,
                item("v1", "Minecraft survival", "Builder", false),
                item("s1", "Minecraft houses", "Builder", true),
                SimpleMediaItem.from(byThumbnail)
            )
        )

        val found = subscriptions.find(PlaylistSearch.getQueryWords("minecraft"), 0)

        assertEquals(3, found.size)
        assertFalse(found[0].isShorts)
        assertTrue(found[1].isShorts)
        assertTrue(found[2].isShorts)
    }

    /**
     * No next page to read (e.g. it came back empty), or none at all
     */
    @Test
    fun completeWithoutAPage() {
        val history = SectionSearch()
        history.addPage(null)

        assertTrue(history.isComplete())
        assertEquals(0, history.size())

        val other = SectionSearch()
        other.addPage(page("next", item("v1", "Minecraft", "Builder", false)))
        other.setComplete()

        assertTrue(other.isComplete())
    }

    private fun page(nextPageKey: String?, vararg items: MediaItem): MediaGroup {
        val group = YouTubeMediaGroup(MediaGroup.TYPE_HISTORY)
        group.updateMediaItems(listOf<MediaItem?>(*items))
        group.updateNextPageKey(nextPageKey)

        return group
    }

    /**
     * @param isShorts the tile of a short (SimpleMediaItem never is one)
     */
    private fun item(videoId: String?, title: String, author: String, isShorts: Boolean): MediaItem {
        val item = SimpleMediaItem.from(video(videoId, title, author))

        if (!isShorts) {
            return item
        }

        return Proxy.newProxyInstance(MediaItem::class.java.classLoader, arrayOf(MediaItem::class.java)) { _, method, args ->
            if ("isShorts" == method.name) true else method.invoke(item, *args.orEmpty())
        } as MediaItem
    }

    private fun video(videoId: String?, title: String, author: String): Video = Video().apply {
        this.videoId = videoId
        this.title = title
        this.author = author
    }

    private fun find(history: SectionSearch, query: String, from: Int = 0): List<String?> = history.find(PlaylistSearch.getQueryWords(query), from).map { it.videoId }
}
