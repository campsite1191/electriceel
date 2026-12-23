package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import android.text.TextUtils

import com.campsite1191.cove.presenter.service.SidebarServiceTesting
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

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
        getPrefs().onAccountChanged(null) // None
        TestAccounts.clearSaved(getPrefs(), AppPrefs.SIDEBAR_DATA)
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        TestAccounts.clearSaved(getPrefs(), AppPrefs.SIDEBAR_DATA)
    }

    @Test
    fun accountSignedInTakesNonesSidebar() {
        val prefs = getPrefs()
        prefs.setSidebarData("none's")

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("none's", prefs.getSidebarData())

        prefs.onAccountChanged(null)

        assertEquals("none's", prefs.getSidebarData())
    }

    /**
     * Saved, it's the account's own: a later change of None's isn't taken
     */
    @Test
    fun takenOnce() {
        val prefs = getPrefs()
        prefs.setSidebarData("none's")
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.onAccountChanged(null)

        prefs.setSidebarData("none's, changed")
        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("none's", prefs.getSidebarData())
    }

    @Test
    fun accountsOwnSidebarKept() {
        val prefs = getPrefs()
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.setSidebarData("first's")
        prefs.onAccountChanged(null)
        prefs.setSidebarData("none's")

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("first's", prefs.getSidebarData())
    }

    /**
     * Picked from another account: the default sidebar, as the other settings start from the defaults
     */
    @Test
    fun accountPickedFromAnotherStartsFromTheDefault() {
        val prefs = getPrefs()
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.setSidebarData("first's")

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertTrue(TextUtils.isEmpty(prefs.getSidebarData()))
    }

    /**
     * None never set up a sidebar: the account starts from the default one
     */
    @Test
    fun noneWithoutSidebarLeavesTheDefault() {
        val prefs = getPrefs()

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(TextUtils.isEmpty(prefs.getSidebarData()))
    }

    private fun getPrefs(): AppPrefs =
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
}
