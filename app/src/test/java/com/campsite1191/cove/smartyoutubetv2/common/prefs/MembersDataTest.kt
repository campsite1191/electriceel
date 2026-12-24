package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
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
import org.robolectric.shadows.ShadowLooper

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class MembersDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @Test
    fun hiddenEverywhereByDefaultWithAGreenLabel() {
        val data = getData()

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, data.getMarkColor())
        assertTrue(data.isHidingEnabledIn(MediaGroup.TYPE_HOME))
        assertTrue(data.isHidingEnabledIn(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertTrue(data.isHidingEnabledIn(MediaGroup.TYPE_CHANNEL))
        assertTrue(data.isHidingEnabledIn(NO_SECTION))
        assertTrue(data.isHidingEnabledIn(MediaGroup.TYPE_SUGGESTIONS))
        assertTrue(data.isHidingEverywhere())
    }

    /**
     * History shows what was watched: marked there, as with the other filters
     */
    @Test
    fun markedInHistoryWhenHidden() {
        val data = getData()

        assertFalse(data.isHidingEnabledIn(MediaGroup.TYPE_HISTORY))
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun markedEverywhereWhenSetToMark() {
        val data = getData()
        data.setMode(SectionFilterData.MODE_MARK)

        assertFalse(data.isHidingEnabledIn(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabledIn(NO_SECTION))
        assertFalse(data.isHidingEverywhere())
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabledIn(NO_SECTION))
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_SUGGESTIONS))
    }

    @Test
    fun neitherWhenSetToShow() {
        val data = getData()
        data.setMode(SectionFilterData.MODE_SHOW)

        assertFalse(data.isHidingEnabledIn(NO_SECTION))
        assertFalse(data.isMarkingEnabledIn(NO_SECTION))
        assertFalse(data.isMarkingEnabledIn(MediaGroup.TYPE_HOME))
    }

    /**
     * A section set to Show shows them as they are; no section still hides them, so none is played next
     */
    @Test
    fun sectionSetToShowIsLeftAlone() {
        val data = getData()
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)

        assertFalse(data.isHidingEnabledIn(MediaGroup.TYPE_HOME))
        assertFalse(data.isMarkingEnabledIn(MediaGroup.TYPE_HOME))
        assertTrue(data.isHidingEnabledIn(NO_SECTION))
    }

    /**
     * The player's suggestions aren't a section of the setting, unlike for the other filters: they go by the mode, as autoplay does
     */
    @Test
    fun suggestionsGoByTheModeAlone() {
        val data = getData()
        data.setMode(MediaGroup.TYPE_SUGGESTIONS, SectionFilterData.MODE_SHOW)

        assertFalse(data.isFilteredSection(MediaGroup.TYPE_SUGGESTIONS))
        assertTrue(data.isHidingEnabledIn(MediaGroup.TYPE_SUGGESTIONS))
        assertFalse(data.isMarkingEnabledIn(MediaGroup.TYPE_SUGGESTIONS))
    }

    /**
     * The quick toggle turned off marks them instead, everywhere
     */
    @Test
    fun quickToggleOffMarksInstead() {
        val data = getData()
        data.setQuickToggleEnabled(true)
        data.setQuickToggleHiding(false)

        assertFalse(data.isHidingEnabledIn(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabledIn(NO_SECTION))
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabledIn(NO_SECTION))
    }

    /**
     * Its own default doesn't change the one of the other filters
     */
    @Test
    fun otherFiltersKeepTheirDefaults() {
        getData()

        assertEquals(SectionFilterData.MODE_SHOW, ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication()).getMode())
    }

    /**
     * Any membership shows them all, and the setting says so
     */
    @Test
    fun membershipShowsThem() {
        val data = getData()

        assertTrue(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
        assertEquals(setOf(CHANNEL), data.getMemberships())
    }

    @Test
    fun noMembershipKeepsThemHidden() {
        val data = getData()

        assertFalse(data.onMembershipsRead(emptyList()))

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())
        assertFalse(isModePicked(data))
    }

    /**
     * A member of none when first read, of a channel joined since when read again
     */
    @Test
    fun channelJoinedLaterShowsThem() {
        val data = getData()
        data.onMembershipsRead(emptyList())

        assertTrue(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
    }

    /**
     * Picked in the settings before they were ever read: the memberships then are known, the mode stays
     */
    @Test
    fun hidePickedBeforeTheyWereReadStays() {
        val data = getData()
        data.setMode(SectionFilterData.MODE_HIDE)

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())
        assertEquals(setOf(CHANNEL), data.getMemberships())
    }

    /**
     * Shown for a membership, then Hide picked: it stays, as long as the memberships are the same
     */
    @Test
    fun hidePickedAgainStays() {
        val data = getData()
        data.onMembershipsRead(listOf(CHANNEL))
        data.setMode(SectionFilterData.MODE_HIDE)

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())
    }

    @Test
    fun channelJoinedAfterHideWasPickedAgainShowsThem() {
        val data = getData()
        data.onMembershipsRead(listOf(CHANNEL))
        data.setMode(SectionFilterData.MODE_HIDE)

        assertTrue(data.onMembershipsRead(listOf(CHANNEL, OTHER_CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
        assertEquals(hashSetOf(CHANNEL, OTHER_CHANNEL), data.getMemberships())
    }

    /**
     * A membership left and joined again isn't new
     */
    @Test
    fun membershipsAreNeverForgotten() {
        val data = getData()
        data.onMembershipsRead(listOf(CHANNEL))
        data.setMode(SectionFilterData.MODE_HIDE)
        data.onMembershipsRead(emptyList())

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())
    }

    @Test
    fun markIsLeftAlone() {
        val data = getData()
        data.setMode(SectionFilterData.MODE_MARK)

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_MARK, data.getMode())
    }

    /**
     * A later value saved first leaves the mode unpicked (saved as "null"): still the default
     */
    @Test
    fun otherValuesSavedFirstLeaveTheModeUnpicked() {
        val data = getData()
        data.setMarkColor(AiSListFilterData.MARK_COLOR_RED)

        assertTrue(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
    }

    @Test
    fun membershipsSurviveRestart() {
        getData().onMembershipsRead(listOf(CHANNEL, OTHER_CHANNEL))
        getData().setMode(SectionFilterData.MODE_HIDE)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(hashSetOf(CHANNEL, OTHER_CHANNEL), restored.getMemberships())
        assertFalse(restored.onMembershipsRead(listOf(CHANNEL)))
        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode())
    }

    /**
     * Each account has its own memberships, and its own mode
     */
    @Test
    fun eachAccountHasItsMemberships() {
        getPrefs().onAccountChanged(TestAccounts.FIRST)
        getData().onMembershipsRead(listOf(CHANNEL))
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        getPrefs().onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_HIDE, getData().getMode())
        assertTrue(getData().getMemberships().isEmpty())

        getPrefs().onAccountChanged(TestAccounts.FIRST)

        assertEquals(SectionFilterData.MODE_SHOW, getData().getMode())
        assertEquals(setOf(CHANNEL), getData().getMemberships())
    }

    companion object {
        /**
         * No section: e.g. a playlist page (see VideoGroup.getFilterSectionId)
         */
        private const val NO_SECTION = -1
        private const val CHANNEL = "UCFLwN7vRu8M057qJF8TsBaA"
        private const val OTHER_CHANNEL = "UCother"

        /**
         * AppPrefs outlives the test, so do the saved values
         */
        private fun clearSaved() {
            TestAccounts.clearSaved(getPrefs(), MembersData::class.java.simpleName)
            TestAccounts.clearSaved(getPrefs(), ShowsData::class.java.simpleName)
            getPrefs().onAccountChanged(null) // reads the cleared values again
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): MembersData = MembersDataEntryPoint.from(RuntimeEnvironment.getApplication())

        /**
         * isModePicked is protected: the test read it from the same package in Java, which Kotlin has no equivalent of
         */
        private fun isModePicked(data: MembersData): Boolean {
            val method = SectionFilterData::class.java.getDeclaredMethod("isModePicked")
            method.isAccessible = true
            return method.invoke(data) as Boolean
        }
    }
}
