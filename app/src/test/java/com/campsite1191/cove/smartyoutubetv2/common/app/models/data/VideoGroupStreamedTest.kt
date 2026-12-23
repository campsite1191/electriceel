package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.StreamedData
import com.campsite1191.cove.di.FilterExclusionDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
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

/**
 * The Streamed or Live setting in the groups of the sections (see StreamedData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupStreamedTest {
    private lateinit var data: StreamedData
    private lateinit var exclusions: FilterExclusionData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = StreamedDataEntryPoint.from(context)
        exclusions = FilterExclusionDataEntryPoint.from(context)
        setMode(SectionFilterData.MODE_MARK)
    }

    @After
    fun tearDown() {
        // The defaults
        data.setMode(SectionFilterData.MODE_MARK)
        exclusions.setExcluded(FilterExclusionData.FILTER_STREAMED, "UCclimbing", "World Climbing", false)
        exclusions.setExcluded(FilterExclusionData.FILTER_WATCH_LATER, "UCclimbing", "World Climbing", false)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun streamedIsMarkedByDefault() {
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createStreamed("Craft Computing • 3.8K views • Streamed 5 hours ago"))
        home.add(createVideo())

        assertEquals(2, home.getSize())
        assertTrue(home.get(0)!!.isStreamedMarked)
        assertFalse(home.get(1)!!.isStreamedMarked)
    }

    @Test
    fun streamedIsHiddenOnlyInPickedSections() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createStreamed("Channel • 11K views • Streamed live on Oct 6, 2026"))
        home.add(createVideo())

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createStreamed("Channel • 11K views • Streamed 7 days ago"))

        assertEquals(1, home.getSize())
        assertEquals("video1", home.get(0)!!.videoId)
        assertEquals(1, gaming.getSize())
        assertFalse(gaming.get(0)!!.isStreamedMarked)
    }

    /**
     * Nothing is hidden from History: it's marked there instead
     */
    @Test
    fun streamedIsMarkedInHistoryInHideMode() {
        setMode(SectionFilterData.MODE_HIDE)

        val history = createGroup(MediaGroup.TYPE_HISTORY)
        history.add(createStreamed("Channel • 11K views • Streamed 7 days ago"))

        assertEquals(1, history.getSize())
        assertTrue(history.get(0)!!.isStreamedMarked)
    }

    /**
     * Search, channel pages and the player's suggestions have no sidebar section: they're picked in the setting as their own sections
     */
    @Test
    fun streamedIsMarkedInSearchOnChannelPagesAndInSuggestions() {
        val search = VideoGroup.from(ArrayList<Video>())
        search.setType(MediaGroup.TYPE_SEARCH)
        search.add(createStreamed("Channel • Streamed 2 weeks ago"))
        val channel = VideoGroup.from(ArrayList<Video>())
        channel.setType(MediaGroup.TYPE_CHANNEL)
        channel.add(createStreamed("Channel • Streamed 2 weeks ago"))
        val suggestions = createSuggestions()
        suggestions.add(createStreamed("Channel • Streamed 2 weeks ago"))

        assertTrue(search.get(0)!!.isStreamedMarked)
        assertTrue(channel.get(0)!!.isStreamedMarked)
        assertTrue(suggestions.get(0)!!.isStreamedMarked)
    }

    /**
     * In the player's suggestions, the videos of the playlist playing (e.g. its playlist, its mix) are left alone, as on a playlist
     * page: the others are hidden
     */
    @Test
    fun playlistPlayingIsLeftAloneInSuggestions() {
        setMode(SectionFilterData.MODE_HIDE)

        val inPlaylist = createStreamed("Channel • Streamed 2 weeks ago")
        inPlaylist.playlistId = "PLplaying"
        val suggestions = createSuggestions()
        suggestions.add(inPlaylist)
        suggestions.add(createStreamed("Channel • Streamed 3 weeks ago"))
        suggestions.add(createVideo())

        assertEquals(2, suggestions.getSize())
        assertEquals(inPlaylist.videoId, suggestions.get(0)!!.videoId)
        assertFalse(suggestions.get(0)!!.isStreamedMarked)
        assertEquals("video1", suggestions.get(1)!!.videoId)
    }

    @Test
    fun showModeLeavesThemAlone() {
        setMode(SectionFilterData.MODE_SHOW)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createStreamed("Channel • Streamed 2 weeks ago"))

        assertEquals(1, home.getSize())
        assertFalse(home.get(0)!!.isStreamedMarked)
    }

    /**
     * A stream that's live now is marked "Live", not "Streamed", whatever its line says
     */
    @Test
    fun liveIsMarkedLive() {
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createLive("Channel • 1.2K watching"))
        home.add(createLive("Channel • Streamed 2 hours ago"))

        assertEquals(2, home.getSize())
        assertTrue(home.get(0)!!.isLiveMarked)
        assertFalse(home.get(0)!!.isStreamedMarked)
        assertTrue(home.get(1)!!.isLiveMarked)
        assertFalse(home.get(1)!!.isStreamedMarked)
    }

    /**
     * Only a stream that ended or that's live now: one to come isn't marked or hidden, whatever its line says
     */
    @Test
    fun liveIsHiddenAndUpcomingIsLeftAlone() {
        setMode(SectionFilterData.MODE_HIDE)

        val upcoming = createStreamed("Channel • Streamed 2 hours ago")
        upcoming.isUpcoming = true

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createLive("Channel • 1.2K watching"))
        home.add(upcoming)

        assertEquals(1, home.getSize())
        assertEquals(upcoming.videoId, home.get(0)!!.videoId)
        assertFalse(home.get(0)!!.isStreamedMarked)
        assertFalse(home.get(0)!!.isLiveMarked)
    }

    /**
     * Nothing is hidden from History: it's marked there instead
     */
    @Test
    fun liveIsMarkedInHistoryInHideMode() {
        setMode(SectionFilterData.MODE_HIDE)

        val history = createGroup(MediaGroup.TYPE_HISTORY)
        history.add(createLive("Channel • 1.2K watching"))

        assertEquals(1, history.getSize())
        assertTrue(history.get(0)!!.isLiveMarked)
    }

    /**
     * The Live section, where every video is a stream, isn't one of the setting's sections
     */
    @Test
    fun liveSectionIsLeftAlone() {
        setMode(SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_LIVE, SectionFilterData.MODE_HIDE)

        val live = createGroup(MediaGroup.TYPE_LIVE)
        live.add(createLive("Channel • 1.2K watching"))
        live.add(createStreamed("Channel • Streamed 2 hours ago"))

        assertEquals(2, live.getSize())
        assertFalse(live.get(0)!!.isLiveMarked)
        assertFalse(live.get(1)!!.isStreamedMarked)
    }

    /**
     * Its channel is excluded from the hiding in the context menu (see FilterExclusionData). Found by the name, which is
     * all most TV cards have.
     */
    @Test
    fun streamedOfAnExcludedChannelIsMarkedInHideMode() {
        setMode(SectionFilterData.MODE_HIDE)
        exclusions.setExcluded(FilterExclusionData.FILTER_STREAMED, "UCclimbing", "World Climbing", true)

        val climbing = createStreamed("World Climbing • 40K views • Streamed 2 days ago")
        climbing.author = "World Climbing"

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(climbing)
        home.add(createStreamed("Channel • 11K views • Streamed 7 days ago"))

        assertEquals(1, home.getSize())
        assertEquals(climbing.videoId, home.get(0)!!.videoId)
        assertTrue(home.get(0)!!.isStreamedMarked)
    }

    @Test
    fun channelExcludedFromAnotherFilterIsHidden() {
        setMode(SectionFilterData.MODE_HIDE)
        exclusions.setExcluded(FilterExclusionData.FILTER_WATCH_LATER, "UCclimbing", "World Climbing", true)

        val climbing = createStreamed("World Climbing • 40K views • Streamed 2 days ago")
        climbing.author = "World Climbing"

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(climbing)

        assertEquals(0, home.getSize())
    }

    @Test
    fun markIsKeptByTheCopy() {
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createStreamed("Channel • Streamed 2 weeks ago"))
        home.add(createLive("Channel • 1.2K watching"))

        assertTrue(Video.from(home.get(0)!!).isStreamedMarked)
        assertTrue(Video.from(home.get(1)!!).isLiveMarked)
    }

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(mode: Int) {
        data.setMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    private companion object {
        private var streamedCount = 0

        private fun createGroup(type: Int): VideoGroup =
            VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

        private fun createSuggestions(): VideoGroup {
            val suggestions = VideoGroup.from(ArrayList<Video>())
            suggestions.setType(MediaGroup.TYPE_SUGGESTIONS)
            return suggestions
        }

        private fun createStreamed(secondTitle: String): Video {
            streamedCount++
            val video = Video()
            video.videoId = "streamed$streamedCount"
            video.title = "Stream $streamedCount"
            video.author = "Channel"
            video.badge = "2:15:39"
            video.secondTitle = secondTitle
            return video
        }

        private fun createLive(secondTitle: String): Video {
            val video = createStreamed(secondTitle)
            video.badge = null
            video.isLive = true
            return video
        }

        private fun createVideo(): Video {
            val video = Video()
            video.videoId = "video1"
            video.title = "Video"
            video.author = "Channel"
            video.secondTitle = "Channel • 5K views • 3 weeks ago"
            return video
        }
    }
}
