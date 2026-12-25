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
        val data = dataProp

        assertEquals(SectionFilterData.MODE_MARK, data.mode)
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, data.markColor)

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
        val data = dataProp

        data.applyMode(SectionFilterData.MODE_HIDE)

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
        val data = dataProp

        data.applyMode(SectionFilterData.MODE_HIDE)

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
        val data = dataProp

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
        assertEquals(SectionFilterData.MODE_HIDE, data.mode)

        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_MARK)

        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_GAMING))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.mode)
    }

    /**
     * Every section gets the mode picked for all of them, the ones set apart before too
     */
    @Test
    fun modeOfAllReplacesEachSectionsMode() {
        val data = dataProp

        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_HIDE)
        data.applyMode(SectionFilterData.MODE_MARK)

        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_GAMING))

        data.applyMode(SectionFilterData.MODE_SHOW)

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SEARCH))
    }

    /**
     * Saved before each section had its own mode: the sections picked then have that mode, the others are shown
     */
    @Test
    fun modeOfAllSavedBeforeAppliesToThePickedSections() {
        saveOld(SectionFilterData.MODE_HIDE, (1 shl MediaGroup.TYPE_HOME) or (1 shl MediaGroup.TYPE_HISTORY))
        val data = dataProp

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HISTORY))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_HIDE, data.mode)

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
        val data = dataProp

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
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
        val data = dataProp

        data.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_HIDE)

        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_SEARCH))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_CHANNEL))
    }

    @Test
    fun sectionModesSurviveRestart() {
        val data = dataProp

        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_SUBSCRIPTIONS, SectionFilterData.MODE_SHOW)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_GAMING))
    }

    @Test
    fun pinnedItemsAreNeverFiltered() {
        val data = dataProp
        val pinnedItemId = "Pinned playlist".hashCode()

        data.applyMode(SectionFilterData.MODE_HIDE)
        data.setMode(pinnedItemId, SectionFilterData.MODE_HIDE)

        assertFalse(data.isEnabled(pinnedItemId))
        assertFalse(data.isEnabled(-1))
    }

    @Test
    fun unknownModeIsTheDefault() {
        val data = dataProp

        data.applyMode(7)

        assertEquals(SectionFilterData.MODE_MARK, data.mode)
    }

    /**
     * The values not set yet are saved as "null" when a later one is set
     */
    @Test
    fun defaultsSurviveSavingLaterValues() {
        val data = dataProp

        data.applyMarkColor(AiSListFilterData.MARK_COLOR_RED)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(SectionFilterData.MODE_MARK, restored.mode)
        assertEquals(AiSListFilterData.MARK_COLOR_RED, restored.markColor)
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_MUSIC))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_HOME))
    }

    /**
     * Set to Show one by one, the sections stay shown after a restart
     */
    @Test
    fun shownSectionsSurviveRestart() {
        val data = dataProp

        for (sectionId in 0..MediaGroup.TYPE_BLOCKED_AI_CHANNELS) {
            data.setMode(sectionId, SectionFilterData.MODE_SHOW)
        }

        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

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
        val data = dataProp

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_SEARCH))
        assertEquals(SectionFilterData.MODE_HIDE, data.getMode(MediaGroup.TYPE_CHANNEL))

        data.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_CHANNEL, SectionFilterData.MODE_MARK)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_SEARCH))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_CHANNEL))
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun valuesSurviveRestart() {
        val data = dataProp

        data.applyMode(SectionFilterData.MODE_MARK)
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)
        data.applyMarkColor(AiSListFilterData.MARK_COLOR_BLUE)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(SectionFilterData.MODE_MARK, restored.mode)
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, restored.markColor)
    }

    /**
     * Show is saved as 0, apart from the default
     */
    @Test
    fun showSurvivesRestart() {
        val data = dataProp

        data.applyMode(SectionFilterData.MODE_SHOW)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(SectionFilterData.MODE_SHOW, restored.mode)
        assertFalse(restored.isEnabled(MediaGroup.TYPE_HOME))
    }

    /**
     * Off is saved as 0, apart from the default green
     */
    @Test
    fun markColorOffSurvivesRestart() {
        val data = dataProp

        data.applyMarkColor(AiSListFilterData.MARK_COLOR_OFF)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertEquals(AiSListFilterData.MARK_COLOR_OFF, dataProp.markColor)
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val appPrefs = prefs
        val data = dataProp

        appPrefs.onAccountChanged(TestAccounts.FIRST)
        data.applyMode(SectionFilterData.MODE_HIDE)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        appPrefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's values
        assertEquals(SectionFilterData.MODE_MARK, data.mode)

        data.applyMode(SectionFilterData.MODE_SHOW)
        ShadowLooper.shadowMainLooper().idle()

        appPrefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals(SectionFilterData.MODE_HIDE, data.mode)

        appPrefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
    }

    /**
     * Off, the quick toggle marks the videos the filter hides. It counts only while it's enabled.
     */
    @Test
    fun quickToggleOffMarksInsteadOfHiding() {
        val data = dataProp

        data.applyMode(SectionFilterData.MODE_HIDE)

        assertFalse(data.isQuickToggleEnabled())
        assertTrue(data.isQuickToggleHiding())

        data.applyQuickToggleHiding(false)
        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingPaused())

        data.applyQuickToggleEnabled(true)
        assertTrue(data.isHidingPaused())
        assertTrue(data.isEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        // What the filter is set to
        assertTrue(data.isSetToHide(MediaGroup.TYPE_HOME))

        data.applyQuickToggleHiding(true)
        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
    }

    @Test
    fun setToHideOnlyInSectionsSetToHideOtherThanHistory() {
        val data = dataProp

        assertFalse(data.isSetToHide(MediaGroup.TYPE_HOME)) // marked by default

        data.applyMode(SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)

        assertTrue(data.isSetToHide(MediaGroup.TYPE_HOME))
        assertFalse(data.isSetToHide(MediaGroup.TYPE_GAMING))
        assertFalse(data.isSetToHide(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun quickToggleSurvivesRestart() {
        val data = dataProp

        data.applyQuickToggleEnabled(true)
        data.applyQuickToggleHiding(false)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertTrue(restored.isQuickToggleEnabled())
        assertFalse(restored.isQuickToggleHiding())
    }

    /**
     * Saved before the quick toggle came, or with only the switch set: it's on
     */
    @Test
    fun quickToggleIsOnUntilTurnedOff() {
        val data = dataProp

        data.applyMarkColor(AiSListFilterData.MARK_COLOR_RED)
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertFalse(dataProp.isQuickToggleEnabled())
        assertTrue(dataProp.isQuickToggleHiding())

        dataProp.applyQuickToggleEnabled(true)
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(dataProp.isQuickToggleEnabled())
        assertTrue(dataProp.isQuickToggleHiding())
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

    private val dataProp: CollaborationsData get() = CollaborationsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
