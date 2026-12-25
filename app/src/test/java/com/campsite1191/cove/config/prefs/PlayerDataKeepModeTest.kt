package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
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

/**
 * The mode kept after the player is the app's, the AFR and the keep option the account's (see PlayerData#clearKeptModeIfOff)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerDataKeepModeTest {
    private var savedAfrEnabled = false
    private var savedKeepMode = false

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        savedAfrEnabled = dataProp.isAfrEnabled
        savedKeepMode = dataProp.isAfrKeepModeEnabled
    }

    @After
    fun tearDown() {
        dataProp.isAfrEnabled = savedAfrEnabled
        dataProp.applyAfrKeepModeEnabled(savedKeepMode)
        dataProp.applyAfrKeepModeMinRate(0)
        dataProp.setAfrSkipFrameRate(48_000, false)
        dataProp.setAfrSkipRefreshRate(47_952, false)
        dataProp.setAfrSkipRefreshRate(24_000, false)
        ShadowLooper.shadowMainLooper().idle()
        ModeSyncManager.instance.clearKeptMode()
        AutoFrameRateHelper.resetForTesting()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun anAccountWithTheKeepOptionOffLetsGoOfTheKeptMode() {
        keep(true)
        dataProp.applyAfrKeepModeEnabled(false)

        dataProp.onProfileChanged()
        ShadowLooper.shadowMainLooper().idle()

        assertFalse(ModeSyncManager.instance.isKeepingMode())
    }

    @Test
    fun anAccountWithTheAfrOffLetsGoOfTheKeptMode() {
        keep(true)
        dataProp.isAfrEnabled = false
        ShadowLooper.shadowMainLooper().idle() // saved

        dataProp.onProfileChanged()
        ShadowLooper.shadowMainLooper().idle()

        assertFalse(ModeSyncManager.instance.isKeepingMode())
    }

    /**
     * The kept mode below the account's lowest rate kept is let go
     */
    @Test
    fun anAccountWithAHigherLowestRateLetsGoOfTheKeptMode() {
        keep(true)
        dataProp.applyAfrKeepModeMinRate(50)

        dataProp.onProfileChanged()
        ShadowLooper.shadowMainLooper().idle()

        assertFalse(ModeSyncManager.instance.isKeepingMode())
    }

    /**
     * The kept mode at a refresh rate the account skips is let go
     */
    @Test
    fun anAccountSkippingTheKeptRateLetsGoOfTheKeptMode() {
        keep(true)
        dataProp.setAfrSkipRefreshRate(24_000, true)

        dataProp.onProfileChanged()
        ShadowLooper.shadowMainLooper().idle()

        assertFalse(ModeSyncManager.instance.isKeepingMode())
    }

    @Test
    fun theLowestRateAndTheSkippedRatesAreSaved() {
        dataProp.applyAfrKeepModeMinRate(48)
        dataProp.setAfrSkipFrameRate(48_000, true)
        dataProp.setAfrSkipRefreshRate(47_952, true)
        dataProp.setAfrSkipRefreshRate(23_976, true)
        dataProp.setAfrSkipRefreshRate(23_976, false)

        dataProp.onProfileChanged()

        assertEquals(48, dataProp.afrKeepModeMinRate)
        assertEquals(listOf(48_000), dataProp.afrSkipFrameRates)
        assertEquals(listOf(47_952), dataProp.afrSkipRefreshRates)
    }

    @Test
    fun anAccountKeepingTheModeKeepsIt() {
        keep(true)

        dataProp.onProfileChanged()
        ShadowLooper.shadowMainLooper().idle()

        assertTrue(ModeSyncManager.instance.isKeepingMode())
    }

    private companion object {
        private val MODE_24HZ = Mode(3, 3840, 2160, 24f)

        private fun keep(keepMode: Boolean) {
            dataProp.isAfrEnabled = true
            dataProp.applyAfrKeepModeEnabled(keepMode)
            ShadowLooper.shadowMainLooper().idle() // saved
            ModeSyncManager.instance.keepMode(MODE_24HZ)
        }

        private val dataProp: PlayerData get() = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
