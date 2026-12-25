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
        prefsValue.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefsValue.onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun eachAccountHasItsOwnSettings() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(TestAccounts.FIRST)

        // Starts from the defaults
        assertTrue(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertFalse(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH))
        assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.getMarkColor(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.REPORT_AS_ANONYMOUS, data.reportAs)
        assertFalse(data.isBlockOnReportEnabled())

        data.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, false)
        data.setEverythingEnabled(AiSListFilterData.LIST_WARNLIST, true)
        data.setMarkColor(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_COLOR_GREEN)
        data.applyReportAs(AiSListFilterData.REPORT_AS_ACCOUNT_NAME)
        data.applyBlockOnReportEnabled(true)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's: every section but Search is on
        assertTrue(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertFalse(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH))
        assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.getMarkColor(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.REPORT_AS_ANONYMOUS, data.reportAs)
        assertFalse(data.isBlockOnReportEnabled())

        data.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        data.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)
        data.setMarkColor(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_COLOR_BLUE)
        data.applyReportAs(AiSListFilterData.REPORT_AS_ANONYMOUS)
        data.applyBlockOnReportEnabled(false)
        ShadowLooper.shadowMainLooper().idle()

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertFalse(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertTrue(data.isEverythingEnabled(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, data.getMarkColor(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.REPORT_AS_ACCOUNT_NAME, data.reportAs)
        assertTrue(data.isBlockOnReportEnabled())

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertTrue(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertTrue(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH))
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, data.getMarkColor(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.REPORT_AS_ANONYMOUS, data.reportAs)
        assertFalse(data.isBlockOnReportEnabled())
    }

    @Test
    fun valuesSurviveRestart() {
        dataProp.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, false)
        dataProp.setEverythingEnabled(AiSListFilterData.LIST_WARNLIST, true)
        dataProp.setMarkColor(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_COLOR_BLUE)
        dataProp.applyReportAs(AiSListFilterData.REPORT_AS_ACCOUNT_NAME)
        dataProp.applyBlockOnReportEnabled(true)
        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        assertFalse(dataProp.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertTrue(dataProp.isEverythingEnabled(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, dataProp.getMarkColor(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.REPORT_AS_ACCOUNT_NAME, dataProp.reportAs)
        assertTrue(dataProp.isBlockOnReportEnabled())
    }

    @Test
    fun everySectionButSearchIsOnByDefault() {
        val data = dataProp

        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            assertFalse(data.isEverythingEnabled(list))

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                assertEquals(section != AiSListFilterData.SECTION_SEARCH, data.isSectionChecked(list, section))
                assertEquals(section != AiSListFilterData.SECTION_SEARCH, data.isSectionEnabled(list, section))
            }
        }
    }

    /**
     * The subscription groups section came after the values saved by index: it moves none of them
     */
    @Test
    fun eachSectionOfEachListHasItsOwnSwitch() {
        val data = dataProp
        val lists = intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)

        // The sections of their own are what this tests: not Everything, all off to start with
        disableSections(data)

        for (list in lists) {
            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                data.setSectionEnabled(list, section, true)

                for (otherList in lists) {
                    for (other in 0 until AiSListFilterData.SECTION_COUNT) {
                        val isOn = otherList == list && other == section
                        assertEquals(isOn, data.isSectionChecked(otherList, other))
                        assertEquals(isOn, data.isSectionEnabled(otherList, other))
                    }
                }

                assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST))
                assertFalse(data.isEverythingEnabled(AiSListFilterData.LIST_WARNLIST))
                assertFalse(data.isBlockOnReportEnabled())

                data.setSectionEnabled(list, section, false)
            }
        }
    }

    @Test
    fun everythingCoversEverySectionWithoutTouchingItsSwitches() {
        val data = dataProp

        disableSections(data)

        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            data.setSectionEnabled(list, AiSListFilterData.SECTION_HOME, true)
            data.setEverythingEnabled(list, true)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                assertTrue(data.isSectionEnabled(list, section))
                assertEquals(section == AiSListFilterData.SECTION_HOME, data.isSectionChecked(list, section))
            }

            data.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                assertEquals(section == AiSListFilterData.SECTION_HOME, data.isSectionEnabled(list, section))
            }
        }
    }

    @Test
    fun subscriptionGroupsSectionHasItsOwnSwitch() {
        val data = dataProp

        disableSections(data)
        data.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS, true)
        data.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS, false)
        assertTrue(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))
        assertFalse(data.isSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))
        assertFalse(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
        assertFalse(data.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_WATCH_LATER))

        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(dataProp.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))
        assertFalse(dataProp.isSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_CHANNEL_GROUPS))
        assertFalse(dataProp.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME))
    }

    private fun disableSections(data: AiSListFilterData) {
        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            data.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                data.setSectionEnabled(list, section, false)
            }
        }
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, AiSListFilterData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: AiSListFilterData get() = AiSListFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
