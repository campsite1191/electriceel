package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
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
 * The videos the service filtered out of a row (see MediaGroup.getFilteredVideoCount), e.g. the watched songs of "Listen again"
 * with Hide watched videos from Home. A row left with its "More music" card only isn't shown (see BrowsePresenter).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupFilteredVideosTest {
    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        GlobalPreferencesEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun rowLeftWithCardsOnlyHasOnlyHiddenVideos() {
        val listenAgain = createGroup(TestMediaGroup(5, createCard()))

        assertEquals(1, listenAgain.getSize())
        assertTrue(listenAgain.hasOnlyHiddenVideos())
    }

    /**
     * Left with the continuation button only, it's dropped like a row left with a card, not continued as an empty one
     * (see BrowsePresenter)
     */
    @Test
    fun rowLeftWithTheContinuationButtonOnlyHasOnlyHiddenVideos() {
        val row = createGroup(TestMediaGroup(5, VideoGroupContinuationTest.createContinuation()))

        assertTrue(row.isEmpty())
        assertTrue(row.hasOnlyHiddenVideos())
    }

    @Test
    fun rowWithAVideoLeftIsKept() {
        assertFalse(createGroup(TestMediaGroup(4, createVideo(), createCard())).hasOnlyHiddenVideos())
    }

    /**
     * A row of cards that lost nothing (e.g. channels)
     */
    @Test
    fun rowOfCardsThatLostNothingIsKept() {
        assertFalse(createGroup(TestMediaGroup(0, createCard())).hasOnlyHiddenVideos())
    }

    /**
     * The next pages of the row add theirs
     */
    @Test
    fun nextPagesAddTheirFilteredVideos() {
        val row = createGroup(TestMediaGroup(0, createCard()))

        VideoGroup.from(row, TestMediaGroup(2))

        assertTrue(row.hasOnlyHiddenVideos())
    }

    private fun createGroup(mediaGroup: MediaGroup): VideoGroup =
        VideoGroup.from(mediaGroup, BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0), 1)

    /**
     * Like "More music" of "Listen again": a mix, no video id
     */
    private fun createCard(): Video = Video().apply {
        itemType = MediaItem.TYPE_PLAYLIST
        playlistId = "RDmore"
        title = "More music"
    }

    private fun createVideo(): Video = Video().apply {
        itemType = MediaItem.TYPE_VIDEO
        videoId = "video1"
        title = "Video"
        author = "Channel"
        secondTitle = "Channel • 5K views • 3 weeks ago"
    }

    private class TestMediaGroup(filteredCount: Int, vararg videos: Video) : MediaGroup {
        private val mFilteredVideoCount = filteredCount
        private val mItems = ArrayList<MediaItem?>()

        init {
            for (video in videos) {
                mItems.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?> get() = mItems

        override val title: String? get() = "Listen again"

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String? get() = null

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = mItems.isEmpty()

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = false

        override val isSearchTopicRow: Boolean get() = false

        override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int get() = mFilteredVideoCount
    }
}
