package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CollaborationsDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefs.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefs.onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun markedByDefaultInEverySection() {
        val data = getData()

        assertEquals(SectionFilterData.MODE_MARK, data.getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, data.getMarkColor())

        for (sectionId in intArrayOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_CHANNEL_UPLOADS,
            MediaGroup.TYPE_MY_VIDEOS,
            MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_CHANNEL
        )) {
            assertEquals(SectionFilterData.MODE_MARK, data.getMode(sectionId))
            assertTrue(data.isMarkingEnabled(sectionId))
            assertFalse(data.isHidingEnabled(sectionId))
        }
    }

    /**
     * Not in the Sections menu, so they can't be turned off there
     */
    @Test
    fun localListsAreNeverFiltered() {
        val data = getData()

        data.setMode(SectionFilterData.MODE_HIDE)

        for (sectionId in intArrayOf(
            MediaGroup.TYPE_SETTINGS,
            MediaGroup.TYPE_PLAYBACK_QUEUE,
            MediaGroup.TYPE_BLOCKED_CHANNELS,
            MediaGroup.TYPE_BLOCKED_AI_CHANNELS
        )) {
            data.setMode(sectionId, SectionFilterData.MODE_MARK)

            assertEquals(SectionFilterData.MODE_SHOW, data.getMode(sectionId))
            assertFalse(data.isEnabled(sectionId))
        }
    }

    /**
     * Nothing is hidden from History: the videos are marked there instead, unless History is set to Show
     */
    @Test
    fun historyIsMarkedNotHidden() {
        val data = getData()

        data.setMode(SectionFilterData.MODE_HIDE)

        assertTrue(data.isEnabled(MediaGroup.TYPE_HISTORY))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HISTORY))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HISTORY))
        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))

        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HISTORY))

        data.setMode(MediaGroup.TYPE_HISTORY, SectionFilterData.MODE_SHOW)

        assertFalse(data.isEnabled(MediaGroup.TYPE_HISTORY))
        assertFalse(data.isMarkingEnabled(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun eachSectionHasItsOwnMode() {
        val data = getData()

        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_HOME))
        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_GAMING))
        assertFalse(data.isEnabled(MediaGroup.TYPE_GAMING))
        // The others keep the default
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        // Hidden in one section is the strongest
        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())

        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_MARK)

        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_GAMING))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode())
    }

    /**
     * Every section gets the mode picked for all of them, the ones set apart before too
     */
    @Test
    fun modeOfAllReplacesEachSectionsMode() {
        val data = getData()

        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_HIDE)
        data.setMode(SectionFilterData.MODE_MARK)

        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_GAMING))

        data.setMode(SectionFilterData.MODE_SHOW)

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SEARCH))
    }

    /**
     * Saved before each section had its own mode: the sections picked then have that mode, the others are shown
     */
    @Test
    fun modeOfAllSavedBeforeAppliesToThePickedSections() {
        saveOld(SectionFilterData.MODE_HIDE, (1 shl MediaGroup.TYPE_HOME) or (1 shl MediaGroup.TYPE_HISTORY))
        val data = getData()

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HISTORY))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())

        // One section picked now: the others keep the mode they had
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HISTORY))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    /**
     * Show saved for all of them before: every section is shown, until one is picked
     */
    @Test
    fun showSavedBeforeShowsEverySection() {
        saveOld(SectionFilterData.MODE_SHOW, Int.MAX_VALUE)
        val data = getData()

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME))

        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_HIDE)

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    /**
     * Mark saved for all of them before, with the sections never set: every section is marked
     */
    @Test
    fun markSavedBeforeWithoutSectionsMarksEverySection() {
        saveOld(SectionFilterData.MODE_MARK)
        val data = getData()

        data.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_HIDE)

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_SEARCH))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_CHANNEL))
    }

    @Test
    fun sectionModesSurviveRestart() {
        val data = getData()

        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_SUBSCRIPTIONS, SectionFilterData.MODE_SHOW)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_GAMING))
    }

    @Test
    fun pinnedItemsAreNeverFiltered() {
        val data = getData()
        val pinnedItemId = "Pinned playlist".hashCode()

        data.setMode(SectionFilterData.MODE_HIDE)
        data.setMode(pinnedItemId, SectionFilterData.MODE_HIDE)

        assertFalse(data.isEnabled(pinnedItemId))
        assertFalse(data.isEnabled(-1))
    }

    @Test
    fun unknownModeIsTheDefault() {
        val data = getData()

        data.setMode(7)

        assertEquals(SectionFilterData.MODE_MARK, data.getMode())
    }

    /**
     * The values not set yet are saved as "null" when a later one is set
     */
    @Test
    fun defaultsSurviveSavingLaterValues() {
        val data = getData()

        data.setMarkColor(AiSListFilterData.MARK_COLOR_RED)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_MARK, restored.getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_RED, restored.getMarkColor())
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_MUSIC))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_HOME))
    }

    /**
     * Set to Show one by one, the sections stay shown after a restart
     */
    @Test
    fun shownSectionsSurviveRestart() {
        val data = getData()

        for (sectionId in 0..MediaGroup.TYPE_BLOCKED_AI_CHANNELS) {
            data.setMode(sectionId, SectionFilterData.MODE_SHOW)
        }

        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    /**
     * Search and Channel pages came after the sidebar sections: the sections saved before have them as the others
     */
    @Test
    fun searchAndChannelPagesHaveTheModeInSectionsSavedBefore() {
        // Home unchecked: the sections added later have the bits that weren't cleared
        saveOld(SectionFilterData.MODE_HIDE, Int.MAX_VALUE and (1 shl MediaGroup.TYPE_HOME).inv())
        val data = getData()

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_SEARCH))
        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_CHANNEL))

        data.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_CHANNEL, SectionFilterData.MODE_MARK)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_SEARCH))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_CHANNEL))
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun valuesSurviveRestart() {
        val data = getData()

        data.setMode(SectionFilterData.MODE_MARK)
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)
        data.setMarkColor(AiSListFilterData.MARK_COLOR_BLUE)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_MARK, restored.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, restored.getMarkColor())
    }

    /**
     * Show is saved as 0, apart from the default
     */
    @Test
    fun showSurvivesRestart() {
        val data = getData()

        data.setMode(SectionFilterData.MODE_SHOW)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode())
        assertFalse(restored.isEnabled(MediaGroup.TYPE_HOME))
    }

    /**
     * Off is saved as 0, apart from the default green
     */
    @Test
    fun markColorOffSurvivesRestart() {
        val data = getData()

        data.setMarkColor(AiSListFilterData.MARK_COLOR_OFF)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertEquals(AiSListFilterData.MARK_COLOR_OFF, getData().getMarkColor())
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val appPrefs = prefs
        val data = getData()

        appPrefs.onAccountChanged(TestAccounts.FIRST)
        data.setMode(SectionFilterData.MODE_HIDE)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        appPrefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's values
        assertEquals(SectionFilterData.MODE_MARK, data.getMode())

        data.setMode(SectionFilterData.MODE_SHOW)
        ShadowLooper.shadowMainLooper().idle()

        appPrefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode())

        appPrefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
    }

    /**
     * Off, the quick toggle marks the videos the filter hides. It counts only while it's enabled.
     */
    @Test
    fun quickToggleOffMarksInsteadOfHiding() {
        val data = getData()

        data.setMode(SectionFilterData.MODE_HIDE)

        assertFalse(data.isQuickToggleEnabled())
        assertTrue(data.isQuickToggleHiding())

        data.setQuickToggleHiding(false)
        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingPaused())

        data.setQuickToggleEnabled(true)
        assertTrue(data.isHidingPaused())
        assertTrue(data.isEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        // What the filter is set to
        assertTrue(data.isSetToHide(MediaGroup.TYPE_HOME))

        data.setQuickToggleHiding(true)
        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
    }

    @Test
    fun setToHideOnlyInSectionsSetToHideOtherThanHistory() {
        val data = getData()

        assertFalse(data.isSetToHide(MediaGroup.TYPE_HOME)) // marked by default

        data.setMode(SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)

        assertTrue(data.isSetToHide(MediaGroup.TYPE_HOME))
        assertFalse(data.isSetToHide(MediaGroup.TYPE_GAMING))
        assertFalse(data.isSetToHide(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun quickToggleSurvivesRestart() {
        val data = getData()

        data.setQuickToggleEnabled(true)
        data.setQuickToggleHiding(false)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertTrue(restored.isQuickToggleEnabled())
        assertFalse(restored.isQuickToggleHiding())
    }

    /**
     * Saved before the quick toggle came, or with only the switch set: it's on
     */
    @Test
    fun quickToggleIsOnUntilTurnedOff() {
        val data = getData()

        data.setMarkColor(AiSListFilterData.MARK_COLOR_RED)
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertFalse(getData().isQuickToggleEnabled())
        assertTrue(getData().isQuickToggleHiding())

        getData().setQuickToggleEnabled(true)
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isQuickToggleEnabled())
        assertTrue(getData().isQuickToggleHiding())
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefs, CollaborationsData::class.java.simpleName)
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does
    }

    /**
     * The values as saved before each section had its own mode (the mode of all of them, the sections it applied to)
     */
    private fun saveOld(vararg values: Any?) {
        prefs.setProfileData(CollaborationsData::class.java.simpleName, Helpers.mergeData(*values))
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does
    }

    private val prefs: AppPrefs
        get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): CollaborationsData = CollaborationsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
