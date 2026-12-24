package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.FileHelpers
import java.io.File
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

/**
 * The ones in use are in MediaServiceData, each account has its own copy
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class HideContentDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
        // As in the other tests: MediaServiceData doesn't read its saved values in them
        getMediaServiceData().setHiddenContentInSettings(0)
    }

    @Test
    fun eachAccountHasItsOwnHiddenContent() {
        val prefs = getPrefs()
        val media = getMediaServiceData()
        getData() // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST)
        getData().setContentHidden(MediaServiceData.CONTENT_MIXES, true)

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's
        assertEquals(MediaServiceData.CONTENT_HIDDEN_DEFAULT, media.getHiddenContentInSettings())

        getData().setContentHidden(MediaServiceData.CONTENT_SHORTS_HOME, true)

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))
        assertFalse(media.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HOME))

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Mixes are hidden by default now (see MediaServiceData#CONTENT_HIDDEN_DEFAULT), in every account
        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))
        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HOME))
    }

    @Test
    fun eachAccountHasItsOwnShortsQuickToggle() {
        val prefs = getPrefs()
        val media = getMediaServiceData()
        getData() // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST)
        getData().applyShortsQuickToggleEnabled(true)
        getData().applyShortsQuickToggleHiding(true)

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(media.isShortsQuickToggleEnabled())
        assertFalse(media.isShortsQuickToggleHiding())

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(media.isShortsQuickToggleEnabled())
        assertTrue(media.isShortsQuickToggleHiding())
    }

    @Test
    fun eachAccountHasItsOwnWatchedQuickToggle() {
        val prefs = getPrefs()
        val media = getMediaServiceData()
        getData() // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST)
        getData().applyWatchedQuickToggleEnabled(true)
        getData().applyWatchedQuickToggleHiding(true)

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(media.isWatchedQuickToggleEnabled())
        assertFalse(media.isWatchedQuickToggleHiding())

        // Its own, apart from the Shorts one
        getData().applyShortsQuickToggleEnabled(true)

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(media.isWatchedQuickToggleEnabled())
        assertTrue(media.isWatchedQuickToggleHiding())
        assertFalse(media.isShortsQuickToggleEnabled())

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(media.isWatchedQuickToggleEnabled())
        assertTrue(media.isShortsQuickToggleEnabled())
    }

    @Test
    fun copiedSettingsAreTheOnesInUse() {
        val prefs = getPrefs()
        val media = getMediaServiceData()
        getData() // the account's, as at the start

        prefs.onAccountChanged(TestAccounts.FIRST)
        getData().setContentHidden(MediaServiceData.CONTENT_MIXES, true)
        prefs.onAccountChanged(TestAccounts.SECOND)

        prefs.copyProfileData(TestAccounts.FIRST)

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))
    }

    /**
     * A version before this one: the ones in use were for all the accounts, each account that has been used keeps them
     */
    @Test
    fun hiddenContentInUseStaysWithEachAccount() {
        val prefs = getPrefs()
        val media = getMediaServiceData()
        prefs.onAccountChanged(TestAccounts.FIRST)
        prefs.setData(TestAccounts.FIRST.name + "_" + SIDEBAR_DATA, "first's") // used before
        prefs.onAccountChanged(TestAccounts.SECOND)
        media.setContentHidden(MediaServiceData.CONTENT_MIXES, true)
        // Never saved
        File(FileHelpers.getFilesDir(prefs.context), PREFS_DIR + "/" + HideContentData.HIDE_CONTENT_DATA).delete()

        getData() // the app starts

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))

        prefs.onAccountChanged(ADDED)

        assertEquals(MediaServiceData.CONTENT_HIDDEN_DEFAULT, media.getHiddenContentInSettings())
    }

    private companion object {
        private const val SIDEBAR_DATA = "sidebar_data" // see AppPrefs
        private const val PREFS_DIR = "app_prefs" // see AppPrefs

        private val ADDED = TestAccounts.named("Added later") // nothing saved under it

        /**
         * AppPrefs outlives the test, so do the saved values. So does MediaServiceData, which doesn't read its saved values in the tests.
         */
        private fun clearSaved() {
            val prefs = getPrefs()
            TestAccounts.clearSaved(prefs, HideContentData.HIDE_CONTENT_DATA)
            TestAccounts.clearSaved(prefs, SIDEBAR_DATA)
            prefs.onAccountChanged(null) // reads the cleared values again
            val media = getMediaServiceData()
            media.setHiddenContentInSettings(MediaServiceData.CONTENT_HIDDEN_DEFAULT)
            media.setShortsQuickToggleEnabled(false)
            media.setShortsQuickToggleHiding(false)
            media.setWatchedQuickToggleEnabled(false)
            media.setWatchedQuickToggleHiding(false)
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): HideContentData = HideContentDataEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getMediaServiceData(): MediaServiceData = MediaServiceData.instance()
    }
}
