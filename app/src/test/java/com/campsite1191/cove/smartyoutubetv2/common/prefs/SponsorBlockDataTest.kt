package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.SponsorBlockDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SponsorBlockDataTest {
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
    }

    @Test
    fun eachAccountHasItsOwnSettings() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.setAction(SponsorSegment.CATEGORY_SPONSOR, SponsorBlockData.ACTION_SHOW_DIALOG)

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's
        assertEquals(SponsorBlockData.ACTION_SKIP_WITH_TOAST, data.getAction(SponsorSegment.CATEGORY_SPONSOR))

        data.setIgnoredDurationMs(10_000L)

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals(SponsorBlockData.ACTION_SHOW_DIALOG, data.getAction(SponsorSegment.CATEGORY_SPONSOR))
        assertEquals(5_000L, data.getIgnoredDurationMs())

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(10_000L, data.getIgnoredDurationMs())
    }

    @Test
    fun actionsSurviveRestart() {
        getData().setAction(SponsorSegment.CATEGORY_INTRO, SponsorBlockData.ACTION_DO_NOTHING)

        // Reads the saved values again: what the next start does
        getData().onProfileChanged()

        assertEquals(SponsorBlockData.ACTION_DO_NOTHING, getData().getAction(SponsorSegment.CATEGORY_INTRO))
    }

    companion object {
        private fun clearSaved() {
            TestAccounts.clearSaved(getPrefs(), SponsorBlockData.SPONSOR_BLOCK_DATA)
            getData().onProfileChanged()
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): SponsorBlockData = SponsorBlockDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
