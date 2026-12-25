package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.SentenceSubtitlesDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.prefs.GlobalPreferences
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
class SentenceSubtitlesDataTest {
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
        assertFalse(dataProp.isEnabled())
    }

    @Test
    fun valueSurvivesRestart() {
        dataProp.applyEnabled(true)
        dataProp.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        restart()

        assertTrue(dataProp.isEnabled())
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.applyEnabled(true)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT)

        // Starts from the default, not the other account's value
        assertFalse(data.isEnabled())

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertTrue(data.isEnabled())
    }

    /**
     * The player hears the change at once, and the account's value applies after a switch of accounts
     */
    @Test
    fun listenersHearChangesAndAccountSwitches() {
        val prefs = prefsValue
        val data = dataProp
        val changes = intArrayOf(0)
        val listener = OnDataChange { changes[0]++ }
        data.registerOnChange(listener)

        data.applyEnabled(true)
        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(2, changes[0])

        data.removeOnChange(listener)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, SentenceSubtitlesData::class.java.simpleName)
        restart()
    }

    /**
     * Reads the saved values again: what the next start does
     */
    private fun restart() {
        prefsValue.onAccountChanged(null)
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: SentenceSubtitlesData get() = SentenceSubtitlesDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        val SECOND_ACCOUNT: Account = TestAccounts.SECOND
    }
}
