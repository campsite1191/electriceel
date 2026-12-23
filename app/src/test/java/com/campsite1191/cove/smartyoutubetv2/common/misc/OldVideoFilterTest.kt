package com.campsite1191.cove.manager

import android.content.Context

import com.campsite1191.cove.config.prefs.OldVideosData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import java.util.ArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class OldVideoFilterTest {
    private lateinit var data: OldVideosData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = OldVideosDataEntryPoint.from(context)
        data.setEnabled(false)
        data.setPeriodMonths(12)
        data.setSectionEnabled(MediaGroup.TYPE_HOME, true)
        data.setSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS, true)
        data.setSectionEnabled(MediaGroup.TYPE_GAMING, false)
    }

    @After
    fun tearDown() {
        data.setEnabled(false)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun ageIsReadFromTheCardText() {
        assertEquals(730, OldVideoFilter.getAgeDays(OLD_INFO))
        assertEquals(21, OldVideoFilter.getAgeDays(NEW_INFO))
        assertEquals(60, OldVideoFilter.getAgeDays("Streamed 2 months ago"))
        assertEquals(1, OldVideoFilter.getAgeDays("1 day ago"))
        assertEquals(0, OldVideoFilter.getAgeDays("5 hours ago"))
        assertEquals(365, OldVideoFilter.getAgeDays("1 Year Ago"))
        assertEquals(90, OldVideoFilter.getAgeDays("3 months ago"))
    }

    @Test
    fun cardWithoutRelativeDateHasNoAge() {
        assertEquals(-1, OldVideoFilter.getAgeDays(null))
        assertEquals(-1, OldVideoFilter.getAgeDays("Some Channel • 1.2K watching"))
        assertEquals(-1, OldVideoFilter.getAgeDays("Some Channel • il y a 2 ans"))
        assertEquals(-1, OldVideoFilter.getAgeDays("Top 10 of 2 years"))
    }

    /**
     * YouTube rounds the age down, so the video shown as the period old is hidden
     */
    @Test
    fun videoAsOldAsThePeriodIsHidden() {
        assertTrue(OldVideoFilter.isOlderThan("1 month ago", 1))
        assertFalse(OldVideoFilter.isOlderThan("4 weeks ago", 1))
        assertTrue(OldVideoFilter.isOlderThan("3 months ago", 3))
        assertFalse(OldVideoFilter.isOlderThan("2 months ago", 3))
        assertTrue(OldVideoFilter.isOlderThan("6 months ago", 6))
        assertFalse(OldVideoFilter.isOlderThan("5 months ago", 6))
        assertTrue(OldVideoFilter.isOlderThan("1 year ago", 12))
        assertFalse(OldVideoFilter.isOlderThan("11 months ago", 12))
        assertTrue(OldVideoFilter.isOlderThan("2 years ago", 24))
        assertFalse(OldVideoFilter.isOlderThan("1 year ago", 24))
        assertFalse(OldVideoFilter.isOlderThan("LIVE", 1))
    }

    @Test
    fun oldVideosAreHiddenOnlyWhileOn() {
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("old", OLD_INFO))
        assertEquals(1, home.getSize())

        data.setEnabled(true)

        val home2 = createGroup(MediaGroup.TYPE_HOME)
        home2.add(createVideo("old", OLD_INFO))
        home2.add(createVideo("new", NEW_INFO))
        assertEquals(1, home2.getSize())
        assertEquals("new", home2.get(0)!!.videoId)
    }

    @Test
    fun oldVideosAreHiddenOnlyInPickedSections() {
        data.setEnabled(true)

        val subscriptions = createGroup(MediaGroup.TYPE_SUBSCRIPTIONS)
        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        subscriptions.add(createVideo("old", OLD_INFO))
        gaming.add(createVideo("old", OLD_INFO))

        assertEquals(0, subscriptions.getSize())
        assertEquals(1, gaming.getSize())

        data.setSectionEnabled(MediaGroup.TYPE_GAMING, true)

        val gaming2 = createGroup(MediaGroup.TYPE_GAMING)
        gaming2.add(createVideo("old", OLD_INFO))

        assertEquals(0, gaming2.getSize())
    }

    @Test
    fun groupWithoutSectionIsNotFiltered() {
        data.setEnabled(true)

        // E.g. a channel page or the search results
        val channel = VideoGroup.from(ArrayList<Video>())
        channel.add(createVideo("old", OLD_INFO))

        assertEquals(1, channel.getSize())
    }

    @Test
    fun cardsWithoutVideoAreNotFiltered() {
        data.setEnabled(true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        val playlist = createVideo(null, OLD_INFO)
        playlist.playlistId = "PL1"
        home.add(playlist)

        assertEquals(1, home.getSize())
    }

    @Test
    fun rowLeftWithCardsOnlyIsReported() {
        data.setEnabled(true)

        // E.g. "Listen again": old videos and a "More music" card
        val cardsLeft = createGroup(MediaGroup.TYPE_HOME)
        cardsLeft.add(createVideo("old", OLD_INFO))
        cardsLeft.add(createCard())

        val videoLeft = createGroup(MediaGroup.TYPE_HOME)
        videoLeft.add(createVideo("old", OLD_INFO))
        videoLeft.add(createVideo("new", NEW_INFO))
        videoLeft.add(createCard())

        // Nothing was hidden: a row of cards (e.g. channels) stays
        val cardsOnly = createGroup(MediaGroup.TYPE_HOME)
        cardsOnly.add(createCard())

        val allHidden = createGroup(MediaGroup.TYPE_HOME)
        allHidden.add(createVideo("old", OLD_INFO))

        assertTrue(cardsLeft.hasOnlyHiddenVideos())
        assertFalse(videoLeft.hasOnlyHiddenVideos())
        assertFalse(cardsOnly.hasOnlyHiddenVideos())
        assertFalse(allHidden.hasOnlyHiddenVideos()) // empty, the view doesn't show it anyway
    }

    @Test
    fun historyAndLocalListsCantBePicked() {
        assertFalse(OldVideoFilter.isSupportedSection(MediaGroup.TYPE_HISTORY))
        assertFalse(OldVideoFilter.isSupportedSection(MediaGroup.TYPE_PLAYBACK_QUEUE))
        assertFalse(OldVideoFilter.isSupportedSection(MediaGroup.TYPE_SETTINGS))
        assertTrue(OldVideoFilter.isSupportedSection(MediaGroup.TYPE_HOME))
        assertTrue(OldVideoFilter.isSupportedSection(MediaGroup.TYPE_KIDS_HOME))
        assertTrue(OldVideoFilter.isSupportedSection(MediaGroup.TYPE_LIVE))
    }

    @Test
    fun periodTitles() {
        val context: Context = RuntimeEnvironment.getApplication()

        assertEquals("1 month", OldVideoFilter.getPeriodTitle(context, 1))
        assertEquals("3 months", OldVideoFilter.getPeriodTitle(context, 3))
        assertEquals("6 months", OldVideoFilter.getPeriodTitle(context, 6))
        assertEquals("1 year", OldVideoFilter.getPeriodTitle(context, 12))
        assertEquals("2 years", OldVideoFilter.getPeriodTitle(context, 24))
    }

    private companion object {
        private const val OLD_INFO = "Some Channel • 1.2M views • 2 years ago"
        private const val NEW_INFO = "Some Channel • 5K views • 3 weeks ago"

        private fun createGroup(type: Int): VideoGroup =
            VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

        private fun createCard(): Video {
            val card = createVideo(null, null)
            card.title = "More music"
            card.playlistId = "RDmore"
            return card
        }

        private fun createVideo(videoId: String?, info: String?): Video {
            val video = Video()
            video.videoId = videoId
            video.title = "Video $videoId"
            video.secondTitle = info
            return video
        }
    }
}
