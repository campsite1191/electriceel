package com.campsite1191.cove.model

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

        assertEquals(0, playlist.all.size)
        assertNull(playlist.current)
    }

    @Test
    fun `a video is appended`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")

        playlist.add(first)
        playlist.add(second)

        assertEquals(listOf(first, second), playlist.all)
    }

    @Test
    fun `an equal current video is replaced in place`() {
        val playlist = playlist()
        val current = video("a")
        val replacement = video("a")
        playlist.add(current)
        playlist.current = current

        playlist.add(replacement)

        assertEquals(1, playlist.all.size)
        assertSame(replacement, playlist.current)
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
        playlist.current = second

        playlist.add(first)

        assertEquals(listOf(second, third, first), playlist.all)
        assertSame(second, playlist.current)
    }

    @Test
    fun `adding the last video again moves the position onto it`() {
        val playlist = playlist()
        val video = video("a")
        playlist.add(video)

        playlist.add(video)

        assertSame(video, playlist.current)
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

        assertEquals(listOf(second, third), playlist.all)
    }

    @Test
    fun `dropping old videos without a position keeps no position`() {
        val playlist = playlist(maxSize = 1)
        playlist.add(video("a"))

        playlist.add(video("b"))

        assertNull(playlist.current)
        assertEquals(listOf(video("b")), playlist.allAfterCurrent)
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
        playlist.current = third

        playlist.add(video("d"))

        assertEquals(listOf(third, video("d")), playlist.all)
        assertSame(third, playlist.current)
    }

    @Test
    fun `the video before the current one loses its media items`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.current = second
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
        playlist.current = current

        playlist.playNext(next)

        assertEquals(listOf(current, next, queued), playlist.all)
    }

    @Test
    fun `play next without a position puts the video first`() {
        val playlist = playlist()
        playlist.add(video("a"))

        playlist.playNext(video("b"))

        assertEquals("b", playlist.all.first().videoId)
    }

    @Test
    fun `play next without a queue adds the video`() {
        val playlist = playlist()

        playlist.playNext(video("a"))

        assertEquals(1, playlist.all.size)
        assertEquals("a", playlist.all.first().videoId)
    }

    @Test
    fun `removing an empty or missing video is ignored`() {
        val playlist = playlist()
        val first = video("a")
        playlist.add(first)

        playlist.remove(null)
        playlist.remove(Video())
        playlist.remove(video("missing"))

        assertEquals(listOf(first), playlist.all)
    }

    @Test
    fun `removing a video before the current one moves the position`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.current = second

        playlist.remove(first)

        assertSame(second, playlist.current)
    }

    @Test
    fun `removing the current video leaves the position on the next one`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.current = first

        playlist.remove(first)

        assertSame(second, playlist.current)
    }

    @Test
    fun `removing the last video leaves the position before it`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.current = second

        playlist.remove(second)

        assertSame(first, playlist.current)
    }

    @Test
    fun `contains and contains after current`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.current = first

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

        assertNull(playlist.next)
        assertNull(playlist.previous)

        playlist.current = first
        assertSame(second, playlist.next)
        assertNull(playlist.previous)

        playlist.current = second
        assertSame(first, playlist.previous)
        assertNull(playlist.next)
        assertFalse(playlist.hasNext())
    }

    @Test
    fun `setting the current video moves the position`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)

        playlist.current = second

        assertSame(second, playlist.current)
    }

    @Test
    fun `setting a video not queued adds it at the end`() {
        val playlist = playlist()
        playlist.add(video("a"))
        val missing = video("b")

        playlist.current = missing

        assertEquals(2, playlist.all.size)
        assertSame(missing, playlist.current)
    }

    @Test
    fun `there is no current video without a position`() {
        val playlist = playlist()
        playlist.add(video("a"))

        assertNull(playlist.current)
    }

    @Test
    fun `the lists are snapshots`() {
        val playlist = playlist()
        playlist.add(video("a"))
        val all = playlist.all
        val afterCurrent = playlist.allAfterCurrent
        val changed = playlist.changedItems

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

        assertEquals(listOf(second, first), playlist.allReversed)
    }

    @Test
    fun `the videos after the current one are its tail`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)

        assertEquals(listOf(first, second), playlist.allAfterCurrent)

        playlist.current = first
        assertEquals(listOf(second), playlist.allAfterCurrent)

        playlist.current = second
        assertEquals(emptyList<Video>(), playlist.allAfterCurrent)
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
        playlist.current = second

        playlist.removeAllAfterCurrent()

        assertEquals(listOf(first, second), playlist.all)
    }

    @Test
    fun `removing all after the current one without a position does nothing`() {
        val playlist = playlist()
        playlist.add(video("a"))

        playlist.removeAllAfterCurrent()

        assertEquals(1, playlist.all.size)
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

        assertEquals(listOf(first, third, second, video("d")), playlist.all)
    }

    @Test
    fun `clearing removes the videos and the position`() {
        val playlist = playlist()
        playlist.add(video("a"))

        playlist.clear()

        assertEquals(0, playlist.all.size)
        assertNull(playlist.current)
    }

    @Test
    fun `clearing the position keeps the videos`() {
        val playlist = playlist()
        playlist.add(video("a"))
        playlist.current = playlist.all.first()

        playlist.clearPosition()

        assertEquals(1, playlist.all.size)
        assertNull(playlist.current)
    }

    @Test
    fun `a sync takes the clone's values and notes the change`() {
        val playlist = playlist()
        val video = video("a").apply { percentWatched = 1.0f }
        playlist.add(video)
        val clone = video.copy().apply { percentWatched = 50.0f }

        playlist.sync(clone)

        assertEquals(50.0f, video.percentWatched, 0.0f)
        assertEquals(listOf(clone), playlist.changedItems)
    }

    @Test
    fun `a sync of null is ignored`() {
        val playlist = playlist()

        playlist.sync(null)

        assertEquals(0, playlist.changedItems.size)
    }

    @Test
    fun `a sync of a video not queued is still noted`() {
        val playlist = playlist()
        val missing = video("missing")

        playlist.sync(missing)

        assertEquals(listOf(missing), playlist.changedItems)
    }

    @Test
    fun `removing all after the last video does nothing`() {
        val playlist = playlist()
        val first = video("a")
        val second = video("b")
        playlist.add(first)
        playlist.add(second)
        playlist.current = second

        playlist.removeAllAfterCurrent()

        assertEquals(listOf(first, second), playlist.all)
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

        assertEquals(0, playlist.changedItems.size)
    }

    @Test
    fun `the instance is a singleton`() {
        assertSame(Playlist.instance(), Playlist.instance())

        Playlist.instance().clear()
    }

    private fun playlist(maxSize: Int = 10): Playlist = Playlist(maxSize)

    private fun video(id: String): Video = Video().apply { videoId = id }
}
