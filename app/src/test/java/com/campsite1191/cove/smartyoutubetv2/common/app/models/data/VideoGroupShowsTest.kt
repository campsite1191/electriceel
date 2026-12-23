package com.campsite1191.cove.model

import android.content.Context

import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.ShowsData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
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
 * The Shows setting in the groups of the sections (see ShowsData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupShowsTest {
    private lateinit var data: ShowsData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = ShowsDataEntryPoint.from(context)
        setMode(SectionFilterData.MODE_SHOW)
    }

    @After
    fun tearDown() {
        // The defaults
        data.setMode(SectionFilterData.MODE_SHOW)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun showIsHiddenOnlyInPickedSections() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createShow())
        home.add(createVideo())

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createShow())

        assertEquals(1, home.getSize())
        assertEquals("video1", home.get(0)!!.videoId)
        assertEquals(1, gaming.getSize())
        assertFalse(gaming.get(0)!!.isShowMarked)
    }

    @Test
    fun showIsMarkedInMarkMode() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createShow())
        home.add(createVideo())

        assertEquals(2, home.getSize())
        assertTrue(home.get(0)!!.isShowMarked)
        assertFalse(home.get(1)!!.isShowMarked)
    }

    /**
     * Search, channel pages and the player's suggestions have no sidebar section: they're picked in the setting as their own sections
     */
    @Test
    fun showIsMarkedInSearchOnChannelPagesAndInSuggestions() {
        setMode(SectionFilterData.MODE_MARK)

        val search = VideoGroup.from(ArrayList<Video>())
        search.setType(MediaGroup.TYPE_SEARCH)
        search.add(createShow())
        val channel = VideoGroup.from(ArrayList<Video>())
        channel.setType(MediaGroup.TYPE_CHANNEL)
        channel.add(createShow())
        val suggestions = createSuggestions()
        suggestions.add(createShow())

        assertTrue(search.get(0)!!.isShowMarked)
        assertTrue(channel.get(0)!!.isShowMarked)
        assertTrue(suggestions.get(0)!!.isShowMarked)

        data.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_SUGGESTIONS, SectionFilterData.MODE_SHOW)

        try {
            val search2 = VideoGroup.from(ArrayList<Video>())
            search2.setType(MediaGroup.TYPE_SEARCH)
            search2.add(createShow())
            assertFalse(search2.get(0)!!.isShowMarked)
            val suggestions2 = createSuggestions()
            suggestions2.add(createShow())
            assertFalse(suggestions2.get(0)!!.isShowMarked)
        } finally {
            data.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_MARK)
            data.setMode(MediaGroup.TYPE_SUGGESTIONS, SectionFilterData.MODE_MARK)
        }
    }

    /**
     * A show card says nothing of the playlist playing, unlike a video of it (see VideoGroup.getFilterSectionId(Video)):
     * it's hidden from the player's suggestions as elsewhere
     */
    @Test
    fun showIsHiddenFromSuggestions() {
        setMode(SectionFilterData.MODE_HIDE)

        val show = createShow()
        show.playlistId = "PLshow"
        val suggestions = createSuggestions()
        suggestions.add(show)
        suggestions.add(createVideo())

        assertEquals(1, suggestions.getSize())
        assertEquals("video1", suggestions.get(0)!!.videoId)
    }

    @Test
    fun showModeLeavesThemAlone() {
        setMode(SectionFilterData.MODE_SHOW)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createShow())

        assertEquals(1, home.getSize())
        assertFalse(home.get(0)!!.isShowMarked)
    }

    /**
     * Recommended shows has nothing else, and an empty row isn't added (see MultipleRowsFragment)
     */
    @Test
    fun rowOfHiddenShowsIsEmpty() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createShow())
        home.add(createShow())

        assertTrue(home.isEmpty())
        assertFalse(home.hasOnlyHiddenVideos())
    }

    @Test
    fun markIsKeptByTheCopy() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createShow())

        val copy = Video.from(home.get(0)!!)

        assertTrue(copy.isShow)
        assertTrue(copy.isShowMarked)
    }

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(mode: Int) {
        data.setMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    private companion object {
        private var showCount = 0

        private fun createGroup(type: Int): VideoGroup =
            VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

        private fun createSuggestions(): VideoGroup {
            val suggestions = VideoGroup.from(ArrayList<Video>())
            suggestions.setType(MediaGroup.TYPE_SUGGESTIONS)
            return suggestions
        }

        /**
         * Like the cards of Recommended shows: a playlist that opens as a show page, with no video id
         */
        private fun createShow(): Video {
            showCount++
            val video = Video()
            video.itemType = MediaItem.TYPE_PLAYLIST
            video.isShow = true
            video.channelId = "VLPLshow$showCount"
            video.title = "Show $showCount"
            video.badge = "434 episodes"
            video.secondTitle = "Latest episode • Channel"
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
