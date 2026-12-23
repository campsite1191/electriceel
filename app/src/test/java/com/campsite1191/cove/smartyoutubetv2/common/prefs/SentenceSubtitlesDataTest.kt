package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.SentenceSubtitlesDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.prefs.GlobalPreferences

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SentenceSubtitlesDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun offByDefault() {
        assertFalse(getData().isEnabled())
    }

    @Test
    fun valueSurvivesRestart() {
        getData().setEnabled(true)
        getData().persistNow()
        ShadowLooper.shadowMainLooper().idle()
        restart()

        assertTrue(getData().isEnabled())
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.setEnabled(true)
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
        val prefs = getPrefs()
        val data = getData()
        val changes = intArrayOf(0)
        val listener = OnDataChange { changes[0]++ }
        data.setOnChange(listener)

        data.setEnabled(true)
        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(2, changes[0])

        data.removeOnChange(listener)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), SentenceSubtitlesData::class.java.simpleName)
        restart()
    }

    /**
     * Reads the saved values again: what the next start does
     */
    private fun restart() {
        getPrefs().onAccountChanged(null)
    }

    private fun getPrefs(): AppPrefs =
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): SentenceSubtitlesData =
        SentenceSubtitlesDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private companion object {
        val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        val SECOND_ACCOUNT: Account = TestAccounts.SECOND
    }
}
