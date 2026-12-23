package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.ExploreTopicsData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.TopChannelsData
import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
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

import java.util.ArrayList

/**
 * The Explore more topics setting in the rows of the sections (see ExploreTopicsData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupExploreTopicsTest {
    private lateinit var data: ExploreTopicsData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = ExploreTopicsDataEntryPoint.from(context)
        setMode(SectionFilterData.MODE_SHOW)
    }

    @After
    fun tearDown() {
        // The defaults
        data.setMode(SectionFilterData.MODE_SHOW)
        TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication()).setMode(SectionFilterData.MODE_SHOW)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun rowIsHiddenOnlyInPickedSections() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME, createTopicRow())
        val gaming = createGroup(MediaGroup.TYPE_GAMING, createTopicRow())

        assertTrue(home.isEmpty())
        assertTrue(home.isHiddenRow())
        assertEquals(3, gaming.getSize())
        assertFalse(gaming.isHiddenRow())
        assertFalse(gaming.get(0)!!.isExploreTopicMarked)
    }

    /**
     * Unlike a row that lost its videos to Hide content, it isn't skipped as one with only hidden videos (see BrowsePresenter)
     */
    @Test
    fun hiddenRowHasNoHiddenVideos() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME, createTopicRow())

        assertFalse(home.hasOnlyHiddenVideos())
        assertTrue(home.isHiddenRow())
    }

    @Test
    fun topicsAreMarkedInMarkMode() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME, createTopicRow())

        assertEquals(3, home.getSize())
        assertFalse(home.isHiddenRow())

        for (video in home.videos) {
            assertTrue(video.isExploreTopicMarked)
            assertFalse(video.isTopChannelMarked)
        }
    }

    @Test
    fun showModeLeavesThemAlone() {
        setMode(SectionFilterData.MODE_SHOW)

        val home = createGroup(MediaGroup.TYPE_HOME, createTopicRow())

        assertEquals(3, home.getSize())
        assertFalse(home.isHiddenRow())
        assertFalse(home.get(0)!!.isExploreTopicMarked)
    }

    /**
     * The row is found by the service, not by its cards: a topic in a row of videos stays
     */
    @Test
    fun topicOfAnotherRowIsLeftAlone() {
        setMode(SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME, TestMediaGroup(false, false, createTopic(), createVideo()))

        assertEquals(2, home.getSize())
        assertFalse(home.isHiddenRow())
        assertFalse(home.get(0)!!.isExploreTopicMarked)
    }

    /**
     * The next page of the row isn't a row of topics by itself (e.g. a continuation), the row is
     */
    @Test
    fun nextPageOfTheRowIsMarked() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME, createTopicRow())
        VideoGroup.from(home, TestMediaGroup(false, false, createTopic()))

        assertEquals(4, home.getSize())
        assertTrue(home.get(3)!!.isExploreTopicMarked)
    }

    @Test
    fun markIsKeptByTheCopy() {
        setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME, createTopicRow())

        assertTrue(Video.from(home.get(0)!!).isExploreTopicMarked)
    }

    /**
     * Each setting has its own kind of row: hiding the topics leaves a row of channels, and hiding the channels leaves a row of topics
     */
    @Test
    fun topChannelsSettingIsApart() {
        setMode(SectionFilterData.MODE_HIDE)
        TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication()).setMode(SectionFilterData.MODE_MARK)

        val channels = createGroup(MediaGroup.TYPE_HOME, TestMediaGroup(true, false, createChannel()))

        assertFalse(channels.isHiddenRow())
        assertTrue(channels.get(0)!!.isTopChannelMarked)

        setMode(SectionFilterData.MODE_MARK)
        TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication()).setMode(SectionFilterData.MODE_HIDE)

        val topics = createGroup(MediaGroup.TYPE_HOME, createTopicRow())

        assertFalse(topics.isHiddenRow())
        assertTrue(topics.get(0)!!.isExploreTopicMarked)
    }

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(mode: Int) {
        data.setMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    private companion object {
        private var topicCount = 0

        private fun createGroup(type: Int, mediaGroup: MediaGroup): VideoGroup =
            VideoGroup.from(mediaGroup, BrowseSection(type, "Section", BrowseSection.TYPE_ROW, 0), 0)

        private fun createTopicRow(): MediaGroup =
            TestMediaGroup(false, true, createTopic(), createTopic(), createTopic())

        /**
         * Like the tiles of Explore more topics: a title and a search query, no video id and no second title
         */
        private fun createTopic(): Video {
            topicCount++
            val video = Video()
            video.itemType = MediaItem.TYPE_UNDEFINED
            video.title = "Topic $topicCount"
            video.searchQuery = "Topic $topicCount"
            return video
        }

        private fun createChannel(): Video {
            val video = Video()
            video.itemType = MediaItem.TYPE_CHANNEL
            video.channelId = "UCchannel1"
            video.title = "Channel"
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

    private class TestMediaGroup(isChannelRow: Boolean, isSearchTopicRow: Boolean, vararg videos: Video) : MediaGroup {
        private val mIsChannelRow = isChannelRow
        private val mIsSearchTopicRow = isSearchTopicRow
        private val items = ArrayList<MediaItem?>()

        init {
            for (video in videos) {
                items.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?> get() = items

        override val title: String? get() = "Explore more topics"

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String? get() = "next"

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = items.isEmpty()

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = mIsChannelRow

        override val isSearchTopicRow: Boolean get() = mIsSearchTopicRow

        override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int get() = 0
    }
}
