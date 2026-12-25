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
        prefsValue.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefsValue.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @Test
    fun hiddenEverywhereByDefaultWithAGreenLabel() {
        val data = dataProp

        assertEquals(SectionFilterData.MODE_HIDE, data.mode)
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, data.markColor)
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
        val data = dataProp

        assertFalse(data.isHidingEnabledIn(MediaGroup.TYPE_HISTORY))
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun markedEverywhereWhenSetToMark() {
        val data = dataProp
        data.applyMode(SectionFilterData.MODE_MARK)

        assertFalse(data.isHidingEnabledIn(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabledIn(NO_SECTION))
        assertFalse(data.isHidingEverywhere())
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabledIn(NO_SECTION))
        assertTrue(data.isMarkingEnabledIn(MediaGroup.TYPE_SUGGESTIONS))
    }

    @Test
    fun neitherWhenSetToShow() {
        val data = dataProp
        data.applyMode(SectionFilterData.MODE_SHOW)

        assertFalse(data.isHidingEnabledIn(NO_SECTION))
        assertFalse(data.isMarkingEnabledIn(NO_SECTION))
        assertFalse(data.isMarkingEnabledIn(MediaGroup.TYPE_HOME))
    }

    /**
     * A section set to Show shows them as they are; no section still hides them, so none is played next
     */
    @Test
    fun sectionSetToShowIsLeftAlone() {
        val data = dataProp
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
        val data = dataProp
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
        val data = dataProp
        data.applyQuickToggleEnabled(true)
        data.applyQuickToggleHiding(false)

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
        dataProp

        assertEquals(SectionFilterData.MODE_SHOW, ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication()).mode)
    }

    /**
     * Any membership shows them all, and the setting says so
     */
    @Test
    fun membershipShowsThem() {
        val data = dataProp

        assertTrue(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
        assertEquals(setOf(CHANNEL), data.memberships)
    }

    @Test
    fun noMembershipKeepsThemHidden() {
        val data = dataProp

        assertFalse(data.onMembershipsRead(emptyList()))

        assertEquals(SectionFilterData.MODE_HIDE, data.mode)
        assertFalse(isModePicked(data))
    }

    /**
     * A member of none when first read, of a channel joined since when read again
     */
    @Test
    fun channelJoinedLaterShowsThem() {
        val data = dataProp
        data.onMembershipsRead(emptyList())

        assertTrue(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
    }

    /**
     * Picked in the settings before they were ever read: the memberships then are known, the mode stays
     */
    @Test
    fun hidePickedBeforeTheyWereReadStays() {
        val data = dataProp
        data.applyMode(SectionFilterData.MODE_HIDE)

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_HIDE, data.mode)
        assertEquals(setOf(CHANNEL), data.memberships)
    }

    /**
     * Shown for a membership, then Hide picked: it stays, as long as the memberships are the same
     */
    @Test
    fun hidePickedAgainStays() {
        val data = dataProp
        data.onMembershipsRead(listOf(CHANNEL))
        data.applyMode(SectionFilterData.MODE_HIDE)

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_HIDE, data.mode)
    }

    @Test
    fun channelJoinedAfterHideWasPickedAgainShowsThem() {
        val data = dataProp
        data.onMembershipsRead(listOf(CHANNEL))
        data.applyMode(SectionFilterData.MODE_HIDE)

        assertTrue(data.onMembershipsRead(listOf(CHANNEL, OTHER_CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
        assertEquals(hashSetOf(CHANNEL, OTHER_CHANNEL), data.memberships)
    }

    /**
     * A membership left and joined again isn't new
     */
    @Test
    fun membershipsAreNeverForgotten() {
        val data = dataProp
        data.onMembershipsRead(listOf(CHANNEL))
        data.applyMode(SectionFilterData.MODE_HIDE)
        data.onMembershipsRead(emptyList())

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_HIDE, data.mode)
    }

    @Test
    fun markIsLeftAlone() {
        val data = dataProp
        data.applyMode(SectionFilterData.MODE_MARK)

        assertFalse(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_MARK, data.mode)
    }

    /**
     * A later value saved first leaves the mode unpicked (saved as "null"): still the default
     */
    @Test
    fun otherValuesSavedFirstLeaveTheModeUnpicked() {
        val data = dataProp
        data.applyMarkColor(AiSListFilterData.MARK_COLOR_RED)

        assertTrue(data.onMembershipsRead(listOf(CHANNEL)))

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
    }

    @Test
    fun membershipsSurviveRestart() {
        dataProp.onMembershipsRead(listOf(CHANNEL, OTHER_CHANNEL))
        dataProp.applyMode(SectionFilterData.MODE_HIDE)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(hashSetOf(CHANNEL, OTHER_CHANNEL), restored.memberships)
        assertFalse(restored.onMembershipsRead(listOf(CHANNEL)))
        assertEquals(SectionFilterData.MODE_HIDE, restored.mode)
    }

    /**
     * Each account has its own memberships, and its own mode
     */
    @Test
    fun eachAccountHasItsMemberships() {
        prefsValue.onAccountChanged(TestAccounts.FIRST)
        dataProp.onMembershipsRead(listOf(CHANNEL))
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefsValue.onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_HIDE, dataProp.mode)
        assertTrue(dataProp.memberships.isEmpty())

        prefsValue.onAccountChanged(TestAccounts.FIRST)

        assertEquals(SectionFilterData.MODE_SHOW, dataProp.mode)
        assertEquals(setOf(CHANNEL), dataProp.memberships)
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
            TestAccounts.clearSaved(prefsValue, MembersData::class.java.simpleName)
            TestAccounts.clearSaved(prefsValue, ShowsData::class.java.simpleName)
            prefsValue.onAccountChanged(null) // reads the cleared values again
        }

        private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private val dataProp: MembersData get() = MembersDataEntryPoint.from(RuntimeEnvironment.getApplication())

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
