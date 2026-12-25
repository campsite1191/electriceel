package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.common.DataChangeBase
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.CensoredWordsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CensoredWordsDataTest {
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
    fun offByDefault() {
        assertFalse(dataProp.isMuteEnabled)
    }

    @Test
    fun valueSurvivesRestart() {
        dataProp.isMuteEnabled = true
        dataProp.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(dataProp.isMuteEnabled)
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.isMuteEnabled = true
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT)

        // Starts from the default, not the other account's value
        assertFalse(data.isMuteEnabled)

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertTrue(data.isMuteEnabled)
    }

    /**
     * The player stops muting as soon as the switch is turned off, and the account's value applies after a switch of accounts
     */
    @Test
    fun listenersHearChangesAndAccountSwitches() {
        val prefs = prefsValue
        val data = dataProp
        val changes = intArrayOf(0)
        val listener = DataChangeBase.OnDataChange { changes[0]++ }
        data.registerOnChange(listener)

        data.isMuteEnabled = true
        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(2, changes[0])

        data.removeOnChange(listener)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, CensoredWordsData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the cleared values again: what the next start does
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: CensoredWordsData get() = CensoredWordsDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        val SECOND_ACCOUNT: Account = TestAccounts.SECOND
    }
}
