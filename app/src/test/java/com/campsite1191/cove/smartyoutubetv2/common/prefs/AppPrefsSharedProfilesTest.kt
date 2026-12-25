package com.campsite1191.cove.config.prefs

import android.text.TextUtils
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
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
 * The accounts with the same name shared the profile named after them: each has its own now (see Account.getProfileName)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AppPrefsSharedProfilesTest {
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
    fun sharedProfileCopiedToTheAccountsOwn() {
        val prefs = prefsValue
        prefs.onAccountChanged(FIRST)
        prefs.setProfileData(GeneralData.GENERAL_DATA, "general")
        prefs.storeSidebarData("sidebar")
        prefs.setData(prefs.stateUpdaterKey, "history")

        prefs.copySharedProfiles(ACCOUNTS)
        prefs.onAccountChanged(SECOND)

        assertEquals("general", prefs.getProfileData(GeneralData.GENERAL_DATA))
        assertEquals("sidebar", prefs.sidebarData)
        assertEquals("history", prefs.stateUpdaterData)
    }

    /**
     * Each has its own from then on
     */
    @Test
    fun copiedOnce() {
        val prefs = prefsValue
        prefs.onAccountChanged(FIRST)
        prefs.storeSidebarData("before")

        prefs.copySharedProfiles(ACCOUNTS)
        prefs.storeSidebarData("after")
        prefs.copySharedProfiles(ACCOUNTS)
        prefs.onAccountChanged(SECOND)

        assertEquals("before", prefs.sidebarData)

        prefs.storeSidebarData("second's")
        prefs.onAccountChanged(FIRST)

        assertEquals("after", prefs.sidebarData)
    }

    /**
     * It never shared one: it starts from the defaults
     */
    @Test
    fun accountThatNeverSharedStartsFromTheDefaults() {
        val prefs = prefsValue
        prefs.onAccountChanged(FIRST)
        prefs.storeSidebarData("first's")

        prefs.copySharedProfiles(ACCOUNTS)
        prefs.onAccountChanged(THIRD)

        assertTrue(TextUtils.isEmpty(prefs.sidebarData))
    }

    /**
     * The settings of each are kept under its own profile, not under the name they have in common
     */
    @Test
    fun sameNameAccountsHaveTheirOwn() {
        val prefs = prefsValue
        prefs.onAccountChanged(FIRST)
        prefs.storeSidebarData("first's")
        prefs.onAccountChanged(THIRD)
        prefs.storeSidebarData("third's")

        assertEquals("first's", prefs.getData(FIRST_PROFILE + "_sidebar_data"))
        assertEquals("third's", prefs.getData(THIRD_PROFILE + "_sidebar_data"))
    }

    private companion object {
        private const val FIRST_PROFILE = "Nathan_Grennan"
        private const val SECOND_PROFILE = "Nathan_Grennan#2"
        private const val THIRD_PROFILE = "Nathan_Grennan#3"
        private val FIRST: Account = TestAccounts.withProfile("Nathan Grennan", "first@example.com", FIRST_PROFILE, null)

        /**
         * It shared the first one's
         */
        private val SECOND: Account = TestAccounts.withProfile("Nathan Grennan", "second@example.com", SECOND_PROFILE, FIRST_PROFILE)

        /**
         * Signed in after each account had its own
         */
        private val THIRD: Account = TestAccounts.withProfile("Nathan Grennan", "third@example.com", THIRD_PROFILE, null)
        private val ACCOUNTS: List<Account> = listOf(FIRST, SECOND, THIRD)
        private val KEYS = arrayOf(
            GeneralData.GENERAL_DATA,
            "sidebar_data",
            "state_updater_data",
            "home_screen_playlists_data",
            "home_screen_channels_data"
        ) // see AppPrefs

        private fun clearSaved() {
            val prefs = prefsValue
            prefs.putString("copied_profile_names", null) // see AppPrefs

            for (profileName in listOf(FIRST_PROFILE, SECOND_PROFILE, THIRD_PROFILE)) {
                for (key in KEYS) {
                    prefs.setData(profileName + "_" + key, "")
                }
            }
        }

        private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
