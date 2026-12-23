package com.campsite1191.cove.model

import android.content.Context

import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.TopChannelsData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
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

/**
 * The Top channels you watch setting in the rows of the sections (see TopChannelsData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupTopChannelsTest {
    private lateinit var data: TopChannelsData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = TopChannelsDataEntryPoint.from(context)
        setMode(SectionFilterData.MODE_SHOW)
    }

    @After
    fun tearDown() {
        // The defaults
        data.setMode(SectionFilterData.MODE_SHOW)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun rowIsHiddenOnlyInPickedSections() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME, createChannelRow())
        val gaming = createGroup(MediaGroup.TYPE_GAMING, createChannelRow())

        assertTrue(home.isEmpty())
        assertTrue(home.isHiddenRow())
        assertEquals(3, gaming.getSize())
        assertFalse(gaming.isHiddenRow())
        assertFalse(gaming.get(0)!!.isTopChannelMarked)
    }

    /**
     * Unlike a row that lost its videos to Hide content, it isn't skipped as one with only hidden videos (see BrowsePresenter)
     */
    @Test
    fun hiddenRowHasNoHiddenVideos() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME, createChannelRow())

        assertFalse(home.hasOnlyHiddenVideos())
        assertTrue(home.isHiddenRow())
    }

    @Test
    fun channelsAreMarkedInMarkMode() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME, createChannelRow())

        assertEquals(3, home.getSize())
        assertFalse(home.isHiddenRow())

        for (video in home.videos) {
            assertTrue(video.isTopChannelMarked)
        }
    }

    @Test
    fun showModeLeavesThemAlone() {
        setMode(SectionFilterData.MODE_SHOW)

        val home = createGroup(MediaGroup.TYPE_HOME, createChannelRow())

        assertEquals(3, home.getSize())
        assertFalse(home.isHiddenRow())
        assertFalse(home.get(0)!!.isTopChannelMarked)
    }

    /**
     * The row is found by the service, not by its cards: a channel in a row of videos stays
     */
    @Test
    fun channelOfAnotherRowIsLeftAlone() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME, TestMediaGroup(false, createChannel(), createVideo()))

        assertEquals(2, home.getSize())
        assertFalse(home.isHiddenRow())
        assertFalse(home.get(0)!!.isTopChannelMarked)
    }

    /**
     * The next page of the row isn't a row of channels by itself (e.g. a continuation), the row is
     */
    @Test
    fun nextPageOfTheRowIsMarked() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME, createChannelRow())
        VideoGroup.from(home, TestMediaGroup(false, createChannel()))

        assertEquals(4, home.getSize())
        assertTrue(home.get(3)!!.isTopChannelMarked)
    }

    @Test
    fun markIsKeptByTheCopy() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME, createChannelRow())

        assertTrue(Video.from(home.get(0)!!).isTopChannelMarked)
    }

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(mode: Int) {
        data.setMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    private class TestMediaGroup(channelRow: Boolean, vararg videos: Video) : MediaGroup {
        private val mIsChannelRow = channelRow
        private val mItems = ArrayList<MediaItem?>()

        init {
            for (video in videos) {
                mItems.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?> get() = mItems

        override val title: String get() = "Top channels you watch"

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String get() = "next"

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = mItems.isEmpty()

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = mIsChannelRow

        override val isSearchTopicRow: Boolean get() = false

        override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int get() = 0
    }

    private companion object {
        private var sChannelCount = 0

        private fun createGroup(type: Int, mediaGroup: MediaGroup): VideoGroup =
            VideoGroup.from(mediaGroup, BrowseSection(type, "Section", BrowseSection.TYPE_ROW, 0), 0)

        private fun createChannelRow(): MediaGroup = TestMediaGroup(true, createChannel(), createChannel(), createChannel())

        /**
         * Like the round tiles of Top channels you watch: a channel id, no video id
         */
        private fun createChannel(): Video {
            sChannelCount++
            val video = Video()
            video.itemType = MediaItem.TYPE_CHANNEL
            video.channelId = "UCchannel$sChannelCount"
            video.title = "Channel $sChannelCount"
            video.secondTitle = "@channel$sChannelCount • 19.9K subscribers"
            return video
        }

        private fun createVideo(): Video {
            val video = Video()
            video.itemType = MediaItem.TYPE_VIDEO
            video.videoId = "video1"
            video.title = "Video"
            video.author = "Channel"
            video.secondTitle = "Channel • 5K views • 3 weeks ago"
            return video
        }
    }
}
