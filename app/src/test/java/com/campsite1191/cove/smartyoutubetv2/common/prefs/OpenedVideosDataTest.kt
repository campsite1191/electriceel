package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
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
class OpenedVideosDataTest {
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

    @Test
    fun openedVideosAreShownByDefault() {
        assertFalse(dataProp.isHidden)
    }

    @Test
    fun valueSurvivesRestart() {
        dataProp.isHidden = true
        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(dataProp.isHidden)
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.isHidden = true
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the default, not the other account's value
        assertFalse(data.isHidden)

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(data.isHidden)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, OpenedVideosData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the cleared values again
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: OpenedVideosData get() = OpenedVideosDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
