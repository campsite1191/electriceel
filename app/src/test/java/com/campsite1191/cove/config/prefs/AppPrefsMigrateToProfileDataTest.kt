package com.campsite1191.cove.config.prefs

import android.text.TextUtils
import com.campsite1191.cove.di.AppPrefsEntryPoint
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
 * Settings that were for all the accounts become each account's own (see AppPrefs.migrateToProfileData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AppPrefsMigrateToProfileDataTest {
    companion object {
        private val KEY = AiSListFilterData::class.java.simpleName
        private const val SIDEBAR_DATA = "sidebar_data" // see AppPrefs
        private const val LAST_PROFILE_NAME = "last_profile_name" // see AppPrefs
        private val ADDED = TestAccounts.named("Added") // nothing saved under it
    }

    @Before
    fun setUp() {
        prefsValue.onAccountChanged(null) // the anonymous account
        prefsValue.resetSharedSettingsProfileForTesting()
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefsValue.onAccountChanged(null)
        prefsValue.resetSharedSettingsProfileForTesting()
        clearSaved()
    }

    @Test
    fun eachUsedAccountKeepsTheSharedOnes() {
        val prefs = prefsValue
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.storeSidebarData("first's") // used before
        prefs.onAccountChanged(TestAccounts.SECOND)
        prefs.setData(KEY, "shared")

        prefs.migrateToProfileData(KEY)

        assertEquals("shared", prefs.getProfileData(KEY))

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals("shared", prefs.getProfileData(KEY))
    }

    @Test
    fun accountsOwnStayTheirs() {
        val prefs = prefsValue
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.setProfileData(KEY, "first's")
        prefs.setData(KEY, "shared")

        prefs.migrateToProfileData(KEY)

        assertEquals("first's", prefs.getProfileData(KEY))
    }

    @Test
    fun accountAddedAfterStartsFromTheDefaults() {
        val prefs = prefsValue
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.setData(KEY, "shared")

        prefs.migrateToProfileData(KEY)
        prefs.onAccountChanged(ADDED)

        assertTrue(TextUtils.isEmpty(prefs.getProfileData(KEY)))
    }

    /**
     * Copied once: the ones an account changes later aren't replaced at the next start
     */
    @Test
    fun onlyOnce() {
        val prefs = prefsValue
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.setData(KEY, "shared")

        prefs.migrateToProfileData(KEY)

        assertTrue(TextUtils.isEmpty(prefs.getData(KEY)))
    }

    /**
     * No account selected yet: the shared ones are the ones in use (see AppPrefs.getProfileKey)
     */
    @Test
    fun keptUntilAnAccountIsSelected() {
        val prefs = prefsValue
        prefs.putString(LAST_PROFILE_NAME, null)
        prefs.setData(KEY, "shared")

        prefs.migrateToProfileData(KEY)

        assertEquals("shared", prefs.getProfileData(KEY))
    }

    private fun clearSaved() {
        val prefs = prefsValue
        TestAccounts.clearSaved(prefs, KEY)
        TestAccounts.clearSaved(prefs, SIDEBAR_DATA)
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
}
