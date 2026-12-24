package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AiSListFilterDataTest {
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
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun eachAccountHasItsOwnSettings() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        data.setMarkColor(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_COLOR_GREEN)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's: every section but Search is on and the lists mark everywhere
        assertTrue(data.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertFalse(data.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH))
        assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.MARK_MODE_ALL, data.getMarkMode(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.getMarkColor(AiSListFilterData.LIST_WARNLIST))

        data.applyReportAs(AiSListFilterData.REPORT_AS_ACCOUNT_NAME)
        ShadowLooper.shadowMainLooper().idle()

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(data.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, data.getMarkColor(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.REPORT_AS_ANONYMOUS, data.reportAs)

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(data.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertEquals(AiSListFilterData.REPORT_AS_ACCOUNT_NAME, data.reportAs)
    }

    @Test
    fun valuesSurviveRestart() {
        getData().applyBlockOnReportEnabled(true)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isBlockOnReportEnabled())
    }

    @Test
    fun quickToggleIsDisabledAndOnByDefault() {
        val data = getData()

        assertFalse(data.isQuickToggleEnabled())
        assertTrue(data.isQuickToggleHiding())
        assertFalse(data.isHidingPaused())

        // Off counts only while it's enabled
        data.applyQuickToggleHiding(false)
        assertFalse(data.isHidingPaused())

        data.applyQuickToggleEnabled(true)
        assertTrue(data.isHidingPaused())
    }

    @Test
    fun quickToggleSurvivesRestart() {
        getData().applyQuickToggleEnabled(true)
        getData().applyQuickToggleHiding(false)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isQuickToggleEnabled())
        assertFalse(getData().isQuickToggleHiding())
    }

    /**
     * Saved before the quick toggle came, or with only the switch set: it's on
     */
    @Test
    fun quickToggleIsOnUntilTurnedOff() {
        getData().applyBlockOnReportEnabled(true)
        ShadowLooper.shadowMainLooper().idle()
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertFalse(getData().isQuickToggleEnabled())
        assertTrue(getData().isQuickToggleHiding())

        getData().applyQuickToggleEnabled(true)
        ShadowLooper.shadowMainLooper().idle()
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isQuickToggleEnabled())
        assertTrue(getData().isQuickToggleHiding())
    }

    @Test
    fun setToHideNeedsAListThatHidesSomewhere() {
        val data = getData()

        // The lists mark everywhere by default: nothing is set to hide then
        data.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_OFF)
        data.setMarkMode(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_MODE_OFF)
        data.setEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST, false)
        data.setEverythingEnabled(AiSListFilterData.LIST_WARNLIST, false)

        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                data.setHideEnabled(list, section, false)
            }
        }

        assertFalse(data.isSetToHide())

        // Only marks in the mark only sections
        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HISTORY, true)
        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNELS, true)
        assertFalse(data.isSetToHide())

        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SUGGESTIONS, true)
        assertTrue(data.isSetToHide())

        // Marks everywhere
        data.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_ALL)
        assertFalse(data.isSetToHide())

        data.setEverythingEnabled(AiSListFilterData.LIST_WARNLIST, true)
        assertTrue(data.isSetToHide())

        // The quick toggle doesn't change what the lists are set to
        data.applyQuickToggleEnabled(true)
        data.applyQuickToggleHiding(false)
        assertTrue(data.isSetToHide())
    }

    @Test
    fun everySectionButSearchIsOnByDefault() {
        val data = getData()

        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            assertFalse(data.isEverythingEnabled(list))

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                assertEquals(section != AiSListFilterData.SECTION_SEARCH, data.isSectionChecked(list, section))
            }

            assertFalse(data.isHideEnabled(list, AiSListFilterData.SECTION_SEARCH))
        }
    }

    /**
     * The subscription groups section came after the values saved by index: it moves none of them
     */
    @Test
    fun eachSectionOfEachListHasItsOwnSwitch() {
        val data = getData()
        val lists = intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)

        // The sections of their own are what this tests: not Everything, all off to start with
        for (list in lists) {
            data.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                data.setHideEnabled(list, section, false)
            }
        }

        for (list in lists) {
            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                data.setHideEnabled(list, section, true)

                for (otherList in lists) {
                    for (other in 0 until AiSListFilterData.SECTION_COUNT) {
                        assertEquals(
                            otherList == list && other == section,
                            data.isSectionChecked(otherList, other)
                        )
                    }
                }

                assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST))
                assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_WARNLIST))
                assertFalse(data.isQuickToggleEnabled())
                assertTrue(data.isQuickToggleHiding())
                assertFalse(data.isBlockOnReportEnabled())

                data.setHideEnabled(list, section, false)
            }
        }
    }

    @Test
    fun subscriptionGroupsSectionIsMarkOnly() {
        val data = getData()

        assertTrue(AiSListFilterData.isMarkOnly(AiSListFilterData.SECTION_CHANNEL_GROUPS))

        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS, true)
        data.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS, false)
        assertFalse(data.isSetToHide())
        assertTrue(data.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))

        ShadowLooper.shadowMainLooper().idle() // saved right away
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isSectionChecked(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))
        assertFalse(getData().isSectionChecked(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), AiSListFilterData::class.java.simpleName)
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): AiSListFilterData = AiSListFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
