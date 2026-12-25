package com.campsite1191.cove.config.prefs

import android.text.TextUtils
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.presenter.service.SidebarServiceTesting
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The sidebar set up before signing in: the account picked from None that has no sidebar of its own yet starts from it, once.
 * An account picked from another account starts from the default one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AppPrefsNoneSidebarTest {
    @Before
    fun setUp() {
        // One made by another test would save the default sidebar of each profile picked (see SidebarService.restoreState)
        SidebarServiceTesting.reset()
        prefsValue.onAccountChanged(null) // None
        TestAccounts.clearSaved(prefsValue, AppPrefs.SIDEBAR_DATA)
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefsValue.onAccountChanged(null)
        TestAccounts.clearSaved(prefsValue, AppPrefs.SIDEBAR_DATA)
    }

    @Test
    fun accountSignedInTakesNonesSidebar() {
        val prefs = prefsValue
        prefs.storeSidebarData("none's")

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("none's", prefs.sidebarData)

        prefs.onAccountChanged(null)

        assertEquals("none's", prefs.sidebarData)
    }

    /**
     * Saved, it's the account's own: a later change of None's isn't taken
     */
    @Test
    fun takenOnce() {
        val prefs = prefsValue
        prefs.storeSidebarData("none's")
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.onAccountChanged(null)

        prefs.storeSidebarData("none's, changed")
        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("none's", prefs.sidebarData)
    }

    @Test
    fun accountsOwnSidebarKept() {
        val prefs = prefsValue
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.storeSidebarData("first's")
        prefs.onAccountChanged(null)
        prefs.storeSidebarData("none's")

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("first's", prefs.sidebarData)
    }

    /**
     * Picked from another account: the default sidebar, as the other settings start from the defaults
     */
    @Test
    fun accountPickedFromAnotherStartsFromTheDefault() {
        val prefs = prefsValue
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.storeSidebarData("first's")

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertTrue(TextUtils.isEmpty(prefs.sidebarData))
    }

    /**
     * None never set up a sidebar: the account starts from the default one
     */
    @Test
    fun noneWithoutSidebarLeavesTheDefault() {
        val prefs = prefsValue

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(TextUtils.isEmpty(prefs.sidebarData))
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
}
