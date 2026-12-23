package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import android.content.Context
import android.view.accessibility.CaptioningManager

import com.campsite1191.cove.di.CaptionStylesDataEntryPoint
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * Off in general but on for captions that have colors, italics or places of their own, or while Android's captions are on, until
 * it's switched (issue #95)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CaptionStylesDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
        setSystemCaptionsEnabled(false)
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
        setSystemCaptionsEnabled(false)
    }

    @Test
    fun unswitched_isOnlyOnForStyledCaptions() {
        val data = getData()

        assertTrue(data.isApplied)
        assertFalse(data.isEnabled(false))
        assertTrue(data.isEnabled(true))
    }

    @Test
    fun unswitched_isOnWhileAndroidsCaptionsAreOn() {
        setSystemCaptionsEnabled(true)

        assertTrue(getData().isEnabled(false))
    }

    @Test
    fun switchedOff_isOffEverywhere() {
        val data = getData()
        setSystemCaptionsEnabled(true)

        data.setEnabled(false)

        assertFalse(data.isApplied)
        assertFalse(data.isEnabled(true))
        assertFalse(data.isEnabled(false))
    }

    @Test
    fun switchedOn_isOnEverywhere() {
        val data = getData()
        data.setEnabled(false)

        data.setEnabled(true)

        assertTrue(data.isApplied)
        assertTrue(data.isEnabled(false))
        assertTrue(data.isEnabled(true))
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.setEnabled(false)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the default, not the other account's
        assertTrue(data.isApplied)

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertFalse(data.isApplied)
    }

    private fun setSystemCaptionsEnabled(enabled: Boolean) {
        val captioningManager =
            RuntimeEnvironment.getApplication().getSystemService(Context.CAPTIONING_SERVICE) as CaptioningManager
        Shadows.shadowOf(captioningManager).setEnabled(enabled)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), CaptionStylesData::class.java.simpleName)
        getPrefs().onAccountChanged(null) // reads the cleared values again: what the next start does
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): CaptionStylesData = CaptionStylesDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
