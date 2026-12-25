package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MusicAutoplayDataEntryPoint
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.util.Utils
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
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class MusicAutoplayDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefs.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefs.onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun offByDefaultWithMusicPlayingContinuously() {
        assertFalse(data.isEnabled)
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, data.musicPlaybackMode)
    }

    @Test
    fun valuesSurviveRestart() {
        data.isEnabled = true
        data.musicPlaybackMode = PlayerConstants.PLAYBACK_MODE_PAUSE
        ShadowLooper.shadowMainLooper().idle() // saved right away
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(data.isEnabled)
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, data.musicPlaybackMode)
    }

    /**
     * The values not set yet are saved as "null" when a later one is set
     */
    @Test
    fun enabledStaysOffWhenOnlyTheModeIsSaved() {
        data.musicPlaybackMode = PlayerConstants.PLAYBACK_MODE_ONE
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertFalse(data.isEnabled)
        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, data.musicPlaybackMode)
    }

    @Test
    fun unknownModeFallsBackToPlayingContinuously() {
        data.musicPlaybackMode = 42

        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, data.musicPlaybackMode)
    }

    @Test
    fun eachAccountHasItsOwnValue() {
        prefs.onAccountChanged(TestAccounts.FIRST)
        data.isEnabled = true
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the default, not the other account's value
        assertFalse(data.isEnabled)

        data.musicPlaybackMode = PlayerConstants.PLAYBACK_MODE_PAUSE
        ShadowLooper.shadowMainLooper().idle()

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(data.isEnabled)
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, data.musicPlaybackMode)

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(data.isEnabled)
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, data.musicPlaybackMode)
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefs, MusicAutoplayData::class.java.simpleName)
        prefs.onAccountChanged(null) // reads the cleared values again: what the next start does
    }

    private val prefs: AppPrefs
        get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val data: MusicAutoplayData
        get() = MusicAutoplayDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
