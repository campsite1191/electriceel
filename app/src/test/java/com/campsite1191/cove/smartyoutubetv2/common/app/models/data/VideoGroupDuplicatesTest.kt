package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.KeywordFilterData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.KeywordFilterDataEntryPoint
import com.campsite1191.cove.manager.DuplicateFilter
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import java.util.ArrayList

/**
 * The rows of a section share a DuplicateFilter: a video is kept by the first row that has it,
 * and left out of the rows below and of the pages a row gets later
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupDuplicatesTest {
    private val filter = DuplicateFilter()
    private lateinit var keywordData: KeywordFilterData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        GlobalPreferencesEntryPoint.from(context)
        keywordData = KeywordFilterDataEntryPoint.from(context)
        clearKeywords()
    }

    @After
    fun tearDown() {
        clearKeywords()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun firstRowKeepsTheVideo() {
        val first = createRow(0, createVideo("a"), createVideo("b"))
        val second = createRow(1, createVideo("b"), createVideo("c"))

        assertEquals(listOf("a", "b"), getVideoIds(first))
        assertEquals(listOf("c"), getVideoIds(second))
        assertEquals(0, first.getDuplicateCount())
        assertEquals(1, second.getDuplicateCount())
    }

    /**
     * A row's next page comes after the rows below it: its videos they have are left out before they're shown
     */
    @Test
    fun nextPageLeavesOutTheVideosOfTheRowsBelow() {
        val first = createRow(0, createVideo("a"))
        val second = createRow(1, createVideo("b"))

        VideoGroup.from(first, TestMediaGroup(createVideo("b"), createVideo("c")))

        assertEquals(listOf("a", "c"), getVideoIds(first))
        assertEquals(listOf("b"), getVideoIds(second))
        assertEquals(1, first.getDuplicateCount())
    }

    @Test
    fun mixIsNotTakenForItsFirstVideo() {
        val first = createRow(0, createMix("a"))
        val second = createRow(1, createVideo("a"), createMix("a"))

        assertEquals(1, first.getSize())
        assertEquals(1, second.getSize())
        assertFalse(second.get(0)!!.isMix())
        assertEquals(1, second.getDuplicateCount())
    }

    /**
     * Its badge has words and it has no duration, like a mix, but it has no playlist
     */
    @Test
    fun upcomingVideoIsTakenForTheVideo() {
        val upcoming = createVideo("a")
        upcoming.badge = "UPCOMING"

        createRow(0, upcoming)
        val second = createRow(1, createVideo("a"))

        assertTrue(second.isEmpty())
        assertEquals(1, second.getDuplicateCount())
    }

    /**
     * E.g. "More music": the row is left with it only, so it isn't shown (see BrowsePresenter.createRowGroups)
     */
    @Test
    fun cardsWithoutAVideoAreKept() {
        createRow(0, createVideo("a"), createCard())
        val second = createRow(1, createVideo("a"), createCard())

        assertEquals(1, second.getSize())
        assertNull(second.get(0)!!.videoId)
        assertTrue(second.hasOnlyHiddenVideos())
    }

    /**
     * A row that shows nothing of the video doesn't keep it from the rows below
     */
    @Test
    fun videoHiddenByAnotherFilterIsLeftForTheRowsBelow() {
        keywordData.addKeyword("reaction")
        val reaction = createVideo("a")
        reaction.title = "Reaction"

        val first = createRow(0, reaction)
        val second = createRow(1, createVideo("a"))

        assertTrue(first.isEmpty())
        assertEquals(listOf("a"), getVideoIds(second))
        assertEquals(0, first.getDuplicateCount())
    }

    @Test
    fun rowsWithoutAFilterKeepTheirVideos() {
        val first = VideoGroup.from(TestMediaGroup(createVideo("a")), HOME, 0)
        val second = VideoGroup.from(TestMediaGroup(createVideo("a")), HOME, 1)

        assertEquals(listOf("a"), getVideoIds(first))
        assertEquals(listOf("a"), getVideoIds(second))
        assertEquals(0, second.getDuplicateCount())
    }

    @Test
    fun filterOfAnotherLoadDoesNotLeaveOutTheVideos() {
        createRow(0, createVideo("a"))
        val reloaded = VideoGroup.from(TestMediaGroup(createVideo("a")), HOME, 0, DuplicateFilter())

        assertEquals(listOf("a"), getVideoIds(reloaded))
    }

    private fun createRow(position: Int, vararg videos: Video): VideoGroup =
        VideoGroup.from(TestMediaGroup(*videos), HOME, position, filter)

    private fun clearKeywords() {
        for (keyword in keywordData.getKeywords()) {
            keywordData.removeKeyword(keyword)
        }
    }

    private companion object {
        private val HOME = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)

        private fun getVideoIds(group: VideoGroup): List<String?> {
            val result = ArrayList<String?>()

            for (video in group.videos) {
                result.add(video.videoId)
            }

            return result
        }

        private fun createVideo(videoId: String): Video {
            val video = Video()
            video.itemType = MediaItem.TYPE_VIDEO
            video.videoId = videoId
            video.title = "Video $videoId"
            video.author = "Channel"
            return video
        }

        /**
         * Starts with the video, has the same id
         */
        private fun createMix(videoId: String): Video {
            val mix = Video()
            mix.itemType = MediaItem.TYPE_PLAYLIST
            mix.videoId = videoId
            mix.playlistId = "RD$videoId"
            mix.badge = "Mix"
            mix.title = "Mix - Video $videoId"
            mix.author = "Channel"
            return mix
        }

        /**
         * Like "More music" of "Listen again": a mix, no video id
         */
        private fun createCard(): Video {
            val card = Video()
            card.itemType = MediaItem.TYPE_PLAYLIST
            card.playlistId = "RDmore"
            card.title = "More music"
            return card
        }
    }

    private class TestMediaGroup(vararg videos: Video) : MediaGroup {
        private val items = ArrayList<MediaItem?>()

        init {
            for (video in videos) {
                items.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?> get() = items

        override val title: String? get() = "Row"

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String? get() = null

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = items.isEmpty()

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = false

        override val isSearchTopicRow: Boolean get() = false

        override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int get() = 0
    }
}
