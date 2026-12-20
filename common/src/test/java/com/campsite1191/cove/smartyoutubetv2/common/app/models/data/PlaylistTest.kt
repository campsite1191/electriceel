package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The queue's positions, trimmed sizes and sync changes, as the player and the queue screens use
 * them. The videos are named by id: [Video.equals] is by id and kind.
 */
class PlaylistTest {
    @Test
    fun `adding an empty video is ignored`() {
        val playlist = playlist()

        playlist.add(null)
        playlist.add(Video())

        assertEquals(0, playlist.getAll().size)
        assertNull(playlist.getCurrent())
    }

    @Test
    fun `a video is appended`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")

        playlist.add(first)
        playlist.add(second)

        assertEquals(listOf(first, second), playlist.getAll())
    }

    @Test
    fun `an equal current video is replaced in place`() {
        val playlist = playlist()
        val current = video("a")
        val replacement = video("a")
        playlist.add(current)
        playlist.setCurrent(current)

        playlist.add(replacement)

        assertEquals(1, playlist.getAll().size)
        assertSame(replacement, playlist.getCurrent())
    }

    @Test
    fun `an already queued video moves to the end`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        val third = video("c")
        playlist.add(first)
        playlist.add(second)
        playlist.add(third)
        playlist.setCurrent(second)

        playlist.add(first)

        assertEquals(listOf(second, third, first), playlist.getAll())
        assertSame(second, playlist.getCurrent())
    }

    @Test
    fun `adding the last video again moves the position onto it`() {
        val playlist = playlist()
        val video = video("a")
        playlist.add(video)

        playlist.add(video)

        assertSame(video, playlist.getCurrent())
    }

    @Test
    fun `the oldest videos are dropped over the size`() {
        val playlist = playlist(maxSize = 2)
        val first = video("a")
        val second = video("b")
        val third = video("c")

        playlist.add(first)
        playlist.add(second)
        playlist.add(third)

        assertEquals(listOf(second, third), playlist.getAll())
    }

    @Test
    fun `dropping old videos without a position keeps no position`() {
        val playlist = playlist(maxSize = 1)
        playlist.add(video("a"))

        playlist.add(video("b"))

        assertNull(playlist.getCurrent())
        assertEquals(listOf(video("b")), playlist.getAllAfterCurrent())
    }

    @Test
    fun `dropping old videos moves the position with them`() {
        val playlist = playlist(maxSize = 2)
        val first = video("a")
        val second = video("b")
        val third = video("c")
        playlist.add(first)
        playlist.add(second)
        playlist.add(third)
        playlist.setCurrent(third)

        playlist.add(video("d"))

        assertEquals(listOf(third, video("d")), playlist.getAll())
        assertSame(third, playlist.getCurrent())
    }

    @Test
    fun `the video before the current one loses its media items`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.setCurrent(second)
        first.nextMediaItem = SimpleMediaItem.from(first)
        first.shuffleMediaItem = SimpleMediaItem.from(first)

        playlist.add(video("c"))

        assertNull(first.nextMediaItem)
        assertNull(first.shuffleMediaItem)
    }

    @Test
    fun `play next puts the video right after the current one`() {
        val playlist = playlist()
        val current = video("a")
        val queued = video("b")
        val next = video("c")
        playlist.add(current)
        playlist.add(queued)
        playlist.setCurrent(current)

        playlist.next(next)

        assertEquals(listOf(current, next, queued), playlist.getAll())
    }

    @Test
    fun `play next without a position puts the video first`() {
        val playlist = playlist()
        playlist.add(video("a"))

        playlist.next(video("b"))

        assertEquals("b", playlist.getAll().first().videoId)
    }

    @Test
    fun `play next without a queue adds the video`() {
        val playlist = playlist()

        playlist.next(video("a"))

        assertEquals(1, playlist.getAll().size)
        assertEquals("a", playlist.getAll().first().videoId)
    }

    @Test
    fun `removing an empty or missing video is ignored`() {
        val playlist = playlist()
        val first = video("a")
        playlist.add(first)

        playlist.remove(null)
        playlist.remove(Video())
        playlist.remove(video("missing"))

        assertEquals(listOf(first), playlist.getAll())
    }

    @Test
    fun `removing a video before the current one moves the position`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.setCurrent(second)

        playlist.remove(first)

        assertSame(second, playlist.getCurrent())
    }

    @Test
    fun `removing the current video leaves the position on the next one`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.setCurrent(first)

        playlist.remove(first)

        assertSame(second, playlist.getCurrent())
    }

    @Test
    fun `removing the last video leaves the position before it`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.setCurrent(second)

        playlist.remove(second)

        assertSame(first, playlist.getCurrent())
    }

    @Test
    fun `contains and contains after current`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.setCurrent(first)

        assertTrue(playlist.contains(first))
        assertFalse(playlist.contains(Video()))
        assertTrue(playlist.containsAfterCurrent(second))
        assertFalse(playlist.containsAfterCurrent(first))
    }

    @Test
    fun `next and previous stop at the ends`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)

        assertNull(playlist.getNext())
        assertNull(playlist.getPrevious())

        playlist.setCurrent(first)
        assertSame(second, playlist.getNext())
        assertNull(playlist.getPrevious())

        playlist.setCurrent(second)
        assertSame(first, playlist.getPrevious())
        assertNull(playlist.getNext())
        assertFalse(playlist.hasNext())
    }

    @Test
    fun `setting the current video moves the position`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)

        playlist.setCurrent(second)

        assertSame(second, playlist.getCurrent())
    }

    @Test
    fun `setting a video not queued adds it at the end`() {
        val playlist = playlist()
        playlist.add(video("a"))
        val missing = video("b")

        playlist.setCurrent(missing)

        assertEquals(2, playlist.getAll().size)
        assertSame(missing, playlist.getCurrent())
    }

    @Test
    fun `there is no current video without a position`() {
        val playlist = playlist()
        playlist.add(video("a"))

        assertNull(playlist.getCurrent())
    }

    @Test
    fun `the lists are snapshots`() {
        val playlist = playlist()
        playlist.add(video("a"))
        val all = playlist.getAll()
        val afterCurrent = playlist.getAllAfterCurrent()
        val changed = playlist.getChangedItems()

        playlist.add(video("b"))

        assertEquals(1, all.size)
        assertEquals(1, afterCurrent.size)
        assertEquals(0, changed.size)
    }

    @Test
    fun `the queue can be read reversed`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)

        assertEquals(listOf(second, first), playlist.getAllReversed())
    }

    @Test
    fun `the videos after the current one are its tail`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)

        assertEquals(listOf(first, second), playlist.getAllAfterCurrent())

        playlist.setCurrent(first)
        assertEquals(listOf(second), playlist.getAllAfterCurrent())

        playlist.setCurrent(second)
        assertEquals(emptyList<Video>(), playlist.getAllAfterCurrent())
    }

    @Test
    fun `removing all after the current one keeps the current and the ones before it`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        val third = video("c")
        playlist.add(first)
        playlist.add(second)
        playlist.add(third)
        playlist.setCurrent(second)

        playlist.removeAllAfterCurrent()

        assertEquals(listOf(first, second), playlist.getAll())
    }

    @Test
    fun `removing all after the current one without a position does nothing`() {
        val playlist = playlist()
        playlist.add(video("a"))

        playlist.removeAllAfterCurrent()

        assertEquals(1, playlist.getAll().size)
    }

    @Test
    fun `adding all replaces the queued copies`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        val third = video("c")
        playlist.add(first)
        playlist.add(second)
        playlist.add(third)

        playlist.addAll(listOf(second, video("d")))

        assertEquals(listOf(first, third, second, video("d")), playlist.getAll())
    }

    @Test
    fun `clearing removes the videos and the position`() {
        val playlist = playlist()
        playlist.add(video("a"))

        playlist.clear()

        assertEquals(0, playlist.getAll().size)
        assertNull(playlist.getCurrent())
    }

    @Test
    fun `clearing the position keeps the videos`() {
        val playlist = playlist()
        playlist.add(video("a"))
        playlist.setCurrent(playlist.getAll().first())

        playlist.clearPosition()

        assertEquals(1, playlist.getAll().size)
        assertNull(playlist.getCurrent())
    }

    @Test
    fun `a sync takes the clone's values and notes the change`() {
        val playlist = playlist()
        val video = video("a").apply { percentWatched = 1.0f }
        playlist.add(video)
        val clone = video.copy().apply { percentWatched = 50.0f }

        playlist.sync(clone)

        assertEquals(50.0f, video.percentWatched, 0.0f)
        assertEquals(listOf(clone), playlist.getChangedItems())
    }

    @Test
    fun `a sync of null is ignored`() {
        val playlist = playlist()

        playlist.sync(null)

        assertEquals(0, playlist.getChangedItems().size)
    }

    @Test
    fun `a sync of a video not queued is still noted`() {
        val playlist = playlist()
        val missing = video("missing")

        playlist.sync(missing)

        assertEquals(listOf(missing), playlist.getChangedItems())
    }

    @Test
    fun `removing all after the last video does nothing`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.setCurrent(second)

        playlist.removeAllAfterCurrent()

        assertEquals(listOf(first, second), playlist.getAll())
    }

    @Test
    fun `the queue size follows the heap`() {
        assertEquals(50, Playlist.maxSizeFor(300L * 1024 * 1024))
        assertEquals(300, Playlist.maxSizeFor(400L * 1024 * 1024))
    }

    @Test
    fun `a new session forgets the changed items`() {
        val playlist = playlist()
        val video = video("a")
        playlist.add(video)
        playlist.sync(video)

        playlist.onNewSession()

        assertEquals(0, playlist.getChangedItems().size)
    }

    @Test
    fun `the instance is a singleton`() {
        assertSame(Playlist.instance(), Playlist.instance())

        Playlist.instance().clear()
    }

    private fun playlist(maxSize: Int = 10): Playlist = Playlist(maxSize)

    private fun video(id: String): Video = Video().apply { videoId = id }
}
