package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.DuplicatesDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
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
class DuplicatesDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun offByDefault() {
        val data = data()

        for (sectionId in SUPPORTED_SECTIONS) {
            assertFalse(data.isSectionEnabled(sectionId))
        }
    }

    @Test
    fun sectionsAreSetOneByOne() {
        val data = data()

        data.setSectionEnabled(MediaGroup.TYPE_HOME, true)
        data.setSectionEnabled(MediaGroup.TYPE_GAMING, true)
        data.setSectionEnabled(MediaGroup.TYPE_HOME, false)

        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_GAMING))
        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_SPORTS))
    }

    @Test
    fun everyRowSectionOfTheFeedsIsSupported() {
        val data = data()

        for (sectionId in SUPPORTED_SECTIONS) {
            data.setSectionEnabled(sectionId, true)

            assertTrue(data.isSectionEnabled(sectionId))
        }
    }

    /**
     * The lists the user made may share their videos, a grid is a single group
     */
    @Test
    fun otherSectionsAreNeverFiltered() {
        val data = data()
        val pinnedItemId = "Pinned playlist".hashCode()
        val sections = intArrayOf(
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_MY_VIDEOS,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_SHORTS,
            pinnedItemId,
            -1
        )

        for (sectionId in sections) {
            data.setSectionEnabled(sectionId, true)

            assertFalse(data.isSectionEnabled(sectionId))
        }
    }

    @Test
    fun valuesSurviveRestart() {
        val data = data()

        data.setSectionEnabled(MediaGroup.TYPE_HOME, true)
        data.setSectionEnabled(MediaGroup.TYPE_LIVE, true)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs().onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = data()

        assertTrue(restored.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(restored.isSectionEnabled(MediaGroup.TYPE_LIVE))
        assertFalse(restored.isSectionEnabled(MediaGroup.TYPE_GAMING))
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val prefs = prefs()
        val data = data()

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.setSectionEnabled(MediaGroup.TYPE_HOME, true)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT)

        // Starts from the defaults, not the other account's values
        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_HOME))

        data.setSectionEnabled(MediaGroup.TYPE_GAMING, true)
        ShadowLooper.shadowMainLooper().idle()

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_GAMING))

        prefs.onAccountChanged(SECOND_ACCOUNT)

        assertFalse(data.isSectionEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isSectionEnabled(MediaGroup.TYPE_GAMING))
    }

    companion object {
        private val FIRST_ACCOUNT: Account = TestAccounts.FIRST
        private val SECOND_ACCOUNT: Account = TestAccounts.SECOND
        private val SUPPORTED_SECTIONS = intArrayOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_KIDS_HOME,
            MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_LIVE,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_NEWS,
            MediaGroup.TYPE_MUSIC
        )

        private fun clearSaved() {
            TestAccounts.clearSaved(prefs(), DuplicatesData::class.java.simpleName)
            prefs().onAccountChanged(null) // reads the saved values again: what the next start does
        }

        private fun prefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun data(): DuplicatesData = DuplicatesDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
