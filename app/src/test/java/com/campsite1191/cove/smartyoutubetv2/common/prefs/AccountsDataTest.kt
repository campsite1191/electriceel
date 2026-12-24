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
        getPrefs().setData(ACCOUNTS_DATA, "")
    }

    @After
    fun tearDown() {
        getPrefs().setData(ACCOUNTS_DATA, "")
        getPrefs().onAccountChanged(null) // reads the cleared values again
        // AppPrefs outlives the test: the listener of this application must not keep reading in the next one
        getPrefs().removeListenersOfType(AccountsData::class.java)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun noneShownByDefault() {
        assertFalse(getData().isNoneAccountHidden())
    }

    @Test
    fun hiddenNoneKeptAfterRestart() {
        getData().applyNoneAccountHidden(true)
        restart()

        assertTrue(getData().isNoneAccountHidden())
    }

    @Test
    fun shownNoneKeptAfterRestart() {
        getData().applyNoneAccountHidden(true)
        getData().applyNoneAccountHidden(false)
        restart()

        assertFalse(getData().isNoneAccountHidden())
    }

    /**
     * Its own field: the account selection on boot is kept apart
     */
    @Test
    fun selectionOnBootKeptApart() {
        getData().selectAccountOnBoot(true)
        getData().applyNoneAccountHidden(true)
        getData().selectAccountOnBoot(false)
        restart()

        assertTrue(getData().isNoneAccountHidden())
        assertFalse(getData().isSelectAccountOnBootEnabled())
    }

    /**
     * Saved by a version without it: the selection on boot, the two unused fields and the passwords (none)
     */
    @Test
    fun noneShownWithOldData() {
        getPrefs().setData(ACCOUNTS_DATA, Helpers.mergeData(true, null, null, Helpers.mergeArray()))
        restart()

        assertFalse(getData().isNoneAccountHidden())
        assertTrue(getData().isSelectAccountOnBootEnabled())
    }

    /**
     * A restart reads the saved data again, as when the app starts.
     */
    private fun restart() {
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): AccountsData = AccountsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
