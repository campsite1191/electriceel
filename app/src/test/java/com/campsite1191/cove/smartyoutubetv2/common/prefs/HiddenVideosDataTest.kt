package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.HiddenVideosData.Section
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.HiddenVideosEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class HiddenVideosDataTest {
    @Before
    fun setUp() {
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun nothingIsHiddenByDefault() {
        val data = getData()

        assertTrue(data.isEmpty)
        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, "video1"))
        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, null))
        assertTrue(data.getSections().isEmpty())
    }

    /**
     * Local to the device, not to the section
     */
    @Test
    fun videoIsHiddenFromEverySection() {
        val data = getData()

        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video1"))

        val sections = intArrayOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_CHANNEL,
            MediaGroup.TYPE_SUGGESTIONS,
            SectionFilterData.SECTION_CHANNEL_GROUPS,
            PINNED_CHANNEL
        )

        for (sectionId in sections) {
            assertTrue("section $sectionId", data.isHidden(sectionId, "video1"))
            assertFalse("section $sectionId", data.isHidden(sectionId, "video2"))
        }
    }

    /**
     * The Unhide section itself, the local lists, the playlists and a place that's no section: nothing is hidden from them, nor left
     * out of them
     */
    @Test
    fun unsupportedSectionsHideNothing() {
        val data = getData()
        val sections = intArrayOf(
            MediaGroup.TYPE_HIDDEN_VIDEOS,
            MediaGroup.TYPE_PLAYBACK_QUEUE,
            MediaGroup.TYPE_UNDEFINED,
            MediaGroup.TYPE_SETTINGS,
            MediaGroup.TYPE_BLOCKED_CHANNELS,
            MediaGroup.TYPE_BLOCKED_AI_CHANNELS,
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_WATCH_LATER
        )

        for (sectionId in sections) {
            assertFalse("section $sectionId", HiddenVideosData.isSupportedSection(sectionId))

            data.hide(sectionId, null, createVideo("video1"))

            assertFalse("section $sectionId", data.isHidden(sectionId, "video1"))
        }

        assertTrue(data.isEmpty)

        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video1"))

        for (sectionId in sections) {
            assertFalse("section $sectionId", data.isHidden(sectionId, "video1"))
        }

        assertTrue(HiddenVideosData.isSupportedSection(SectionFilterData.SECTION_CHANNEL_GROUPS))
        assertTrue(HiddenVideosData.isSupportedSection(MediaGroup.TYPE_SEARCH))
        assertTrue(HiddenVideosData.isSupportedSection(PINNED_CHANNEL))
    }

    @Test
    fun videoWithoutIdIsNotHidden() {
        val data = getData()

        data.hide(MediaGroup.TYPE_HOME, null, createVideo(null))
        data.hide(MediaGroup.TYPE_HOME, null, null)

        assertTrue(data.isEmpty)
    }

    @Test
    fun unhideShowsItAgainEverywhere() {
        val data = getData()

        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video1"))
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video2"))

        data.unhide("video1")
        data.unhide("video3")
        data.unhide(null)

        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, "video1"))
        assertFalse(data.isHidden(MediaGroup.TYPE_SEARCH, "video1"))
        assertTrue(data.isHidden(MediaGroup.TYPE_SEARCH, "video2"))

        data.unhide("video2")

        assertTrue(data.isEmpty)
    }

    /**
     * One row of the Unhide section has it: the one of the section it was hidden from last
     */
    @Test
    fun hiddenAgainFromAnotherSectionMovesToItsRow() {
        val data = getData()

        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video1"))
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video2"))
        data.hide(PINNED_CHANNEL, "Climbing channel", createVideo("video1"))

        for (current in listOf(data, getDataReadAgain())) {
            val sections = current.getSections()

            assertEquals(2, sections.size)
            assertEquals(MediaGroup.TYPE_HOME, sections[0].sectionId)
            assertEquals(listOf("video2"), getIds(sections[0]))
            assertEquals(PINNED_CHANNEL, sections[1].sectionId)
            assertEquals(listOf("video1"), getIds(sections[1]))
        }

        getData().unhide("video1")

        assertEquals(1, getData().getSections().size)
        assertFalse(getData().isHidden(MediaGroup.TYPE_HOME, "video1"))
    }

    /**
     * Saved while each section had its own, a video can be there for more than one: it's one, in the row it was hidden from last
     */
    @Test
    fun videoSavedForMoreThanOneSectionIsRestoredOnce() {
        val sectionIds = listOf(MediaGroup.TYPE_SEARCH, MediaGroup.TYPE_HOME, MediaGroup.TYPE_SEARCH)
        val titles = listOf<String?>(null, null, null)
        val cards = listOf(
            createVideo("video1").toString(),
            createVideo("video2").toString(),
            createVideo("video1").toString()
        )
        getPrefs().setProfileData(
            HiddenVideosData.HIDDEN_VIDEOS_DATA,
            Helpers.mergeData(
                Helpers.mergeList(sectionIds),
                Helpers.mergeList(titles),
                Helpers.mergeList(cards)
            )
        )
        getData().onProfileChanged()

        val data = getData()
        val sections = data.getSections()

        assertEquals(2, sections.size)
        assertEquals(MediaGroup.TYPE_HOME, sections[0].sectionId)
        assertEquals(listOf("video2"), getIds(sections[0]))
        assertEquals(MediaGroup.TYPE_SEARCH, sections[1].sectionId)
        assertEquals(listOf("video1"), getIds(sections[1]))

        data.unhide("video1")

        assertFalse(data.isHidden(MediaGroup.TYPE_SEARCH, "video1"))
        assertEquals(1, data.getSections().size)
    }

    /**
     * A row per section, in the order of the oldest video still hidden from each, the newest hidden first.
     * Hidden again, it's the newest.
     */
    @Test
    fun sectionsHaveTheNewestHiddenFirst() {
        val data = getData()

        data.hide(MediaGroup.TYPE_SEARCH, null, createVideo("search1"))
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("home1"))
        data.hide(MediaGroup.TYPE_SEARCH, null, createVideo("search2"))
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("home2"))

        var sections = data.getSections()

        assertEquals(2, sections.size)
        assertEquals(MediaGroup.TYPE_SEARCH, sections[0].sectionId)
        assertEquals(listOf("search2", "search1"), getIds(sections[0]))
        assertEquals(MediaGroup.TYPE_HOME, sections[1].sectionId)
        assertEquals(listOf("home2", "home1"), getIds(sections[1]))

        data.hide(MediaGroup.TYPE_SEARCH, null, createVideo("search1"))
        data.hide(MediaGroup.TYPE_SEARCH, null, createVideo("search2"))
        sections = data.getSections()

        assertEquals(MediaGroup.TYPE_HOME, sections[0].sectionId)
        assertEquals(listOf("search2", "search1"), getIds(sections[1]))
    }

    /**
     * What the card showed, nothing of the row it was in
     */
    @Test
    fun cardSurvivesRestart() {
        val video = createVideo("video1")
        video.secondTitle = "Climber · 3 days ago"
        video.channelId = "UCclimber"
        video.cardImageUrl = "https://i.ytimg.com/vi/video1/hqdefault.jpg"
        video.badge = "12:34"
        video.reloadPageKey = "continuation"
        video.percentWatched = 50f
        getData().hide(MediaGroup.TYPE_HOME, null, video)
        getData().onProfileChanged()

        val restored = getData()

        assertTrue(restored.isHidden(MediaGroup.TYPE_HOME, "video1"))

        val card = restored.getSections()[0].videos[0]

        assertEquals("Video video1", card.title)
        assertEquals("Climber · 3 days ago", card.secondTitle.toString())
        assertEquals("UCclimber", card.channelId)
        assertEquals("https://i.ytimg.com/vi/video1/hqdefault.jpg", card.cardImageUrl)
        assertEquals("12:34", card.badge)
        assertEquals(MediaItem.TYPE_VIDEO, card.itemType)
        assertNull(card.reloadPageKey)
        assertEquals(-1f, card.percentWatched, 0f)
    }

    /**
     * A section without a title of its own keeps the one it had (e.g. a pinned channel)
     */
    @Test
    fun titleOfThePinnedSectionSurvivesRestart() {
        getData().hide(PINNED_CHANNEL, "Climbing channel", createVideo("video1"))
        getData().hide(MediaGroup.TYPE_HOME, null, createVideo("video2"))
        getData().onProfileChanged()

        val sections = getData().getSections()

        assertEquals("Climbing channel", sections[0].title)
        assertNull(sections[1].title)
    }

    @Test
    fun oldestHiddenAreShownAgainPastTheLimit() {
        val data = getData()

        for (i in 0 until HiddenVideosData.MAX_VIDEOS) {
            data.hide(MediaGroup.TYPE_HOME, null, createVideo("video$i"))
        }

        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video0")) // the newest again
        data.hide(MediaGroup.TYPE_SEARCH, null, createVideo("newest"))

        assertTrue(data.isHidden(MediaGroup.TYPE_HOME, "video0"))
        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, "video1"))
        assertTrue(data.isHidden(MediaGroup.TYPE_HOME, "video2"))
        assertTrue(data.isHidden(MediaGroup.TYPE_SEARCH, "newest"))

        getData().onProfileChanged()
        val restored = getData()

        assertEquals(HiddenVideosData.MAX_VIDEOS, restored.getSections()[0].videos.size + restored.getSections()[1].videos.size)
        assertFalse(restored.isHidden(MediaGroup.TYPE_HOME, "video1"))
        assertTrue(restored.isHidden(MediaGroup.TYPE_SEARCH, "newest"))
    }

    @Test
    fun eachAccountHasItsOwn() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("first"))

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, "first"))

        data.hide(MediaGroup.TYPE_HOME, null, createVideo("second"))

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(data.isHidden(MediaGroup.TYPE_HOME, "first"))
        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, "second"))

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(data.isHidden(MediaGroup.TYPE_HOME, "first"))
        assertTrue(data.isHidden(MediaGroup.TYPE_HOME, "second"))
    }

    /**
     * Not settings: copying another account's settings leaves them alone
     */
    @Test
    fun copyingSettingsKeepsTheHiddenVideos() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("first"))
        prefs.onAccountChanged(TestAccounts.SECOND)
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("second"))

        prefs.copyProfileData(TestAccounts.FIRST)
        getData().onProfileChanged()

        assertTrue(getData().isHidden(MediaGroup.TYPE_HOME, "second"))
        assertFalse(getData().isHidden(MediaGroup.TYPE_HOME, "first"))
    }

    /**
     * The sidebar's sections in their default order, then the subscription groups, the pinned sections, search, the channel pages
     * and the player's suggestions
     */
    @Test
    fun rowsAreInTheOrderOfTheSidebar() {
        val sidebarOrder = listOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_SHORTS,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY
        )
        val otherPinned = "Other".hashCode()
        val sections = ArrayList<Section>()

        for (sectionId in intArrayOf(
            MediaGroup.TYPE_SUGGESTIONS,
            PINNED_CHANNEL,
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_CHANNEL,
            SectionFilterData.SECTION_CHANNEL_GROUPS,
            MediaGroup.TYPE_SEARCH,
            otherPinned,
            MediaGroup.TYPE_HOME
        )) {
            sections.add(Section(sectionId, null, ArrayList()))
        }

        val result = ArrayList<Int>()

        for (section in HiddenVideosData.sortForRows(sections, sidebarOrder)) {
            result.add(section.sectionId)
        }

        assertEquals(
            listOf(
                MediaGroup.TYPE_HOME,
                MediaGroup.TYPE_HISTORY,
                SectionFilterData.SECTION_CHANNEL_GROUPS,
                PINNED_CHANNEL,
                otherPinned,
                MediaGroup.TYPE_SEARCH,
                MediaGroup.TYPE_CHANNEL,
                MediaGroup.TYPE_SUGGESTIONS
            ),
            result
        )
    }

    /**
     * A pinned section whose id changed (see SidebarService.normalizeGroupIds) takes its row of the Unhide section
     */
    @Test
    fun hiddenVideosGoWithTheirSectionsNewId() {
        val data = getData()
        val newSection = "New climbing channel".hashCode()

        data.hide(PINNED_CHANNEL, "Climbing", createVideo("video1"))
        data.hide(PINNED_CHANNEL, "Climbing", createVideo("video2"))
        data.hide(newSection, "Climbing again", createVideo("video4"))
        data.hide(MediaGroup.TYPE_HOME, null, createVideo("video3"))

        data.moveSections(mapOf(PINNED_CHANNEL to newSection))

        for (current in listOf(data, getDataReadAgain())) {
            val sectionIds = ArrayList<Int>()
            var moved: Section? = null

            for (section in current.getSections()) {
                sectionIds.add(section.sectionId)

                if (section.sectionId == newSection) {
                    moved = section
                }
            }

            assertEquals(listOf(newSection, MediaGroup.TYPE_HOME), sectionIds)
            assertEquals(listOf("video4", "video2", "video1"), getIds(moved!!))
            assertEquals("Climbing again", moved.title)
            assertTrue(current.isHidden(MediaGroup.TYPE_HOME, "video1"))
        }
    }

    companion object {
        private val PINNED_CHANNEL = "Climbing channel".hashCode()

        private fun getDataReadAgain(): HiddenVideosData {
            getData().onProfileChanged()
            return getData()
        }

        private fun getIds(section: Section): List<String?> {
            val result = ArrayList<String?>()

            for (video in section.videos) {
                result.add(video.videoId)
            }

            return result
        }

        private fun createVideo(videoId: String?): Video {
            val video = Video()
            video.itemType = MediaItem.TYPE_VIDEO
            video.videoId = videoId
            video.title = "Video $videoId"
            return video
        }

        private fun clearSaved() {
            TestAccounts.clearSaved(getPrefs(), HiddenVideosData.HIDDEN_VIDEOS_DATA)
            getData().onProfileChanged()
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): HiddenVideosData = HiddenVideosEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
