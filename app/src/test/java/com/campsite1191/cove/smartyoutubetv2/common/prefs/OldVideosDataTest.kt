package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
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

private val FIRST_ACCOUNT: Account = TestAccounts.FIRST
private val SECOND_ACCOUNT: Account = TestAccounts.SECOND

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class OldVideosDataTest {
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
    fun offByDefaultWithOneYearPeriod() {
        val data = getData()

        assertFalse(data.isEnabled())
        assertFalse(data.isQuickToggleEnabled())
        assertEquals(12, data.periodMonths)
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
    }

    @Test
    fun homeAndSubscriptionsByDefault() {
        val data = getData()

        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_GAMING))
        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun sectionsAreSetOneByOne() {
        val data = getData()

        data.setSectionEnabled(MediaGroup.TYPE_HOME, false)
        data.setSectionEnabled(MediaGroup.TYPE_KIDS_HOME, true)

        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_KIDS_HOME))
        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun hidingNeedsTheFilterAndTheSection() {
        val data = getData()

        data.applyEnabled(true)

        assertTrue(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_GAMING))
    }

    @Test
    fun periodIsKeptWhileOff() {
        val data = getData()

        data.applyPeriodMonths(3)
        data.applyEnabled(true)
        data.applyEnabled(false)

        assertEquals(3, data.periodMonths)
    }

    @Test
    fun pinnedItemsAreNeverFiltered() {
        val data = getData()
        val pinnedItemId = "Pinned playlist".hashCode()

        data.applyEnabled(true)
        data.setSectionEnabled(pinnedItemId, true)

        assertFalse(data.isHidingEnabled(pinnedItemId))
        assertFalse(data.isHidingEnabled(-1))
    }

    /**
     * The values not set yet are saved as "null" when a later one is set
     */
    @Test
    fun defaultsSurviveSavingLaterValues() {
        val data = getData()

        data.applyQuickToggleEnabled(true)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertTrue(restored.isQuickToggleEnabled())
        assertFalse(restored.isEnabled())
        assertEquals(12, restored.periodMonths)
        assertTrue(restored.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(restored.isSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun valuesSurviveRestart() {
        val data = getData()

        data.applyEnabled(true)
        data.applyPeriodMonths(6)
        data.setSectionEnabled(MediaGroup.TYPE_HOME, false)
        data.setSectionEnabled(MediaGroup.TYPE_MUSIC, true)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertTrue(restored.isEnabled())
        assertEquals(6, restored.periodMonths)
        assertFalse(restored.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(restored.isSectionEnabled(MediaGroup.TYPE_MUSIC))
        assertTrue(restored.isSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val appPrefs = prefs
        val data = getData()

        appPrefs.onAccountChanged(FIRST_ACCOUNT)
        data.applyPeriodMonths(3)
        data.applyQuickToggleEnabled(true)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        appPrefs.onAccountChanged(SECOND_ACCOUNT)

        // Starts from the defaults, not the other account's values
        assertEquals(12, data.periodMonths)
        assertFalse(data.isQuickToggleEnabled())

        data.applyPeriodMonths(6)
        ShadowLooper.shadowMainLooper().idle()

        appPrefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(3, data.periodMonths)
        assertTrue(data.isQuickToggleEnabled())

        appPrefs.onAccountChanged(SECOND_ACCOUNT)

        assertEquals(6, data.periodMonths)
        assertFalse(data.isQuickToggleEnabled())
    }

    @Test
    fun copiedFromAnotherAccount() {
        val appPrefs = prefs
        val data = getData()

        appPrefs.onAccountChanged(FIRST_ACCOUNT)
        data.applyPeriodMonths(3)
        ShadowLooper.shadowMainLooper().idle()
        appPrefs.onAccountChanged(SECOND_ACCOUNT)

        assertEquals(12, data.periodMonths)

        appPrefs.copyProfileData(FIRST_ACCOUNT)

        assertEquals(3, data.periodMonths)
    }

    @Test
    fun accountChangeIsAnnounced() {
        val data = getData()
        val changes = intArrayOf(0)
        val listener = OnDataChange { changes[0]++ }
        data.registerOnChange(listener)

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertTrue(changes[0] > 0)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefs, OldVideosData::class.java.simpleName)
        prefs.onAccountChanged(null) // reads the cleared values again
    }

    private val prefs: AppPrefs
        get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): OldVideosData = OldVideosDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
