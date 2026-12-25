package com.campsite1191.cove.ui.playback

import android.app.Application
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.ui.glue.PlayerAdapter
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ChapterSeekBarTest {
    private fun chapter(title: String, startMs: Long) = object : ChapterItem {
        override val title: String = title
        override val startTimeMs: Long = startMs
        override val cardImageUrl: String? = null
    }

    @Test
    fun findChapterAtReturnsExpectedChapterAcrossBoundaries() {
        assertNull(findChapterAt(emptyList(), 5_000L))

        val chapters = listOf(
            chapter("Intro", 0L),
            chapter("Setup", 30_000L),
            chapter("Demo", 120_000L)
        )

        assertNull(findChapterAt(chapters.drop(1), 10_000L))
        assertEquals("Intro", findChapterAt(chapters, 0L)?.title)
        assertEquals("Intro", findChapterAt(chapters, 29_999L)?.title)
        assertEquals("Setup", findChapterAt(chapters, 30_000L)?.title)
        assertEquals("Setup", findChapterAt(chapters, 119_999L)?.title)
        assertEquals("Demo", findChapterAt(chapters, 120_000L)?.title)
        assertEquals("Demo", findChapterAt(chapters, 999_999L)?.title)
    }

    @Test
    fun coveVideoPlayerGlueKeepsSponsorSegmentsAndChaptersIndependent() {
        val context = RuntimeEnvironment.getApplication()
        val glue = CoveVideoPlayerGlue(
            context,
            mock(PlayerAdapter::class.java),
            mock(VideoPlayerGlue.OnActionClickedListener::class.java)
        )
        val state = TransportState()
        glue.transportState = state

        val seg = SeekBarSegment().apply {
            startProgress = 0.1f
            endProgress = 0.2f
            color = 0xFF00FF00.toInt()
        }
        val chapters = listOf(chapter("Intro", 0L), chapter("Main", 60_000L))

        glue.updateSeekBarSegments(listOf(seg))
        glue.updateChapters(chapters)

        assertEquals(1, state.segments.size)
        assertEquals(2, state.chapters.size)

        glue.updateSeekBarSegments(emptyList())
        assertEquals(0, state.segments.size)
        assertEquals(2, state.chapters.size)

        glue.updateChapters(null)
        assertEquals(0, state.chapters.size)
    }
}
