package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AccountsDataEntryPoint
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Hide None (User interface > Skins): the account button of the classic skin never switches to no account. Kept for the
 * device, with the other account settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AccountsDataTest {
    companion object {
        private const val ACCOUNTS_DATA = "accounts_data"
    }

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefsValue.setData(ACCOUNTS_DATA, "")
    }

    @After
    fun tearDown() {
        prefsValue.setData(ACCOUNTS_DATA, "")
        prefsValue.onAccountChanged(null) // reads the cleared values again
        // AppPrefs outlives the test: the listener of this application must not keep reading in the next one
        prefsValue.removeListenersOfType(AccountsData::class.java)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun noneShownByDefault() {
        assertFalse(dataProp.isNoneAccountHidden())
    }

    @Test
    fun hiddenNoneKeptAfterRestart() {
        dataProp.applyNoneAccountHidden(true)
        restart()

        assertTrue(dataProp.isNoneAccountHidden())
    }

    @Test
    fun shownNoneKeptAfterRestart() {
        dataProp.applyNoneAccountHidden(true)
        dataProp.applyNoneAccountHidden(false)
        restart()

        assertFalse(dataProp.isNoneAccountHidden())
    }

    /**
     * Its own field: the account selection on boot is kept apart
     */
    @Test
    fun selectionOnBootKeptApart() {
        dataProp.selectAccountOnBoot(true)
        dataProp.applyNoneAccountHidden(true)
        dataProp.selectAccountOnBoot(false)
        restart()

        assertTrue(dataProp.isNoneAccountHidden())
        assertFalse(dataProp.isSelectAccountOnBootEnabled())
    }

    /**
     * Saved by a version without it: the selection on boot, the two unused fields and the passwords (none)
     */
    @Test
    fun noneShownWithOldData() {
        prefsValue.setData(ACCOUNTS_DATA, Helpers.mergeData(true, null, null, Helpers.mergeArray()))
        restart()

        assertFalse(dataProp.isNoneAccountHidden())
        assertTrue(dataProp.isSelectAccountOnBootEnabled())
    }

    /**
     * A restart reads the saved data again, as when the app starts.
     */
    private fun restart() {
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: AccountsData get() = AccountsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
