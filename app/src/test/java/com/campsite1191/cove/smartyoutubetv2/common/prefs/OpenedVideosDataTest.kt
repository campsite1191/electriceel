package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class OpenedVideosDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun openedVideosAreShownByDefault() {
        assertFalse(getData().isHidden)
    }

    @Test
    fun valueSurvivesRestart() {
        getData().isHidden = true
        ShadowLooper.shadowMainLooper().idle() // saved right away
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isHidden)
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = getPrefs()
        val data = getData()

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
        TestAccounts.clearSaved(getPrefs(), OpenedVideosData::class.java.simpleName)
        getPrefs().onAccountChanged(null) // reads the cleared values again
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): OpenedVideosData = OpenedVideosDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
