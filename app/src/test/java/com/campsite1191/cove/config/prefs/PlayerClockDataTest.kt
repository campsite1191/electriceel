package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerClockDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import org.junit.After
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
class PlayerClockDataTest {
    companion object {
        private val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        private val SECOND_ACCOUNT: Account = TestAccounts.SECOND
    }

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

    /**
     * The clocks stay on the screen, as before the setting
     */
    @Test
    fun autoHideOffByDefault() {
        assertFalse(dataProp.isAutoHideEnabled)
    }

    @Test
    fun valueSurvivesRestart() {
        dataProp.isAutoHideEnabled = true
        dataProp.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(dataProp.isAutoHideEnabled)
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.isAutoHideEnabled = true
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT)

        // Starts from the default, not the other account's value
        assertFalse(data.isAutoHideEnabled)

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertTrue(data.isAutoHideEnabled)
    }

    /**
     * Copied to an account that shares another's settings, as the other settings of the player
     */
    @Test
    fun isAccountData() {
        val keys = AppPrefs::class.java.getDeclaredField("PROFILE_DATA_KEYS")
        keys.isAccessible = true

        assertTrue((keys.get(null) as Array<String>).contains(PlayerClockData::class.java.simpleName))
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, PlayerClockData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the cleared values again: what the next start does
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: PlayerClockData get() = PlayerClockDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
