package com.campsite1191.cove.playback.autoframerate.internal

import android.app.Activity
import android.view.Display
import android.view.Window
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowDisplay
import org.robolectric.shadows.ShadowDisplayManager

/**
 * The refresh rate that stands for the video's mode while Android 14 ignores the mode (see UhdHelper#syncPreferredRefreshRate)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UhdHelperRefreshRateTest {
    private lateinit var window: Window

    @Before
    fun setUp() {
        val display = Shadow.extract<ShadowDisplay>(ShadowDisplay.getDefaultDisplay())
        display.setRealWidth(3840)
        display.setRealHeight(2160)
        // The display's mode in Robolectric is id 0: listed too, for the display to find it
        ShadowDisplayManager.setSupportedModes(
            Display.DEFAULT_DISPLAY,
            mode(0, 3840, 2160, 60f),
            mode(UHD_60, 3840, 2160, 60f),
            mode(UHD_24, 3840, 2160, 24f),
            mode(FHD_24, 1920, 1080, 24f),
            mode(UHD_23_976, 3840, 2160, 24_000f / 1_001f)
        )
        window = Robolectric.buildActivity(Activity::class.java).setup().get().window
    }

    @After
    fun tearDown() {
        // Not known again (see UhdHelper#setDefaultModeSize)
        for (name in arrayOf("defaultModeWidth", "defaultModeHeight")) {
            val field = UhdHelper::class.java.getDeclaredField(name)
            field.isAccessible = true
            field.setInt(null, 0)
        }
    }

    @Test
    fun aModeOfTheDisplaysSizeIsAskedForByItsRateToo() {
        askFor(UHD_60)

        UhdHelper.updatePreferredDisplayModeId(window, UHD_24)

        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(24f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun anNtscModeIsAskedForByItsExactRate() {
        askFor(UHD_60)

        UhdHelper.updatePreferredDisplayModeId(window, UHD_23_976)

        assertEquals(24_000f / 1_001f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun aModeOfAnotherSizeIsNotAskedForByItsRate() {
        // The rate alone would be the display's size at 24 Hz: another resolution while the mode is ignored
        askFor(UHD_60)

        UhdHelper.updatePreferredDisplayModeId(window, FHD_24)

        assertEquals(FHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(0f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun theRateGoesWithTheModeWhenItsTakenBack() {
        askFor(UHD_60)
        UhdHelper.updatePreferredDisplayModeId(window, UHD_24)

        assertTrue(UhdHelper.clearPreferredDisplayModeId(window))

        assertEquals(0, window.attributes.preferredDisplayModeId)
        assertEquals(0f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun syncSetsTheRateOfTheModeAskedFor() {
        askFor(UHD_24)

        UhdHelper.syncPreferredRefreshRate(window)

        assertEquals(24f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun theSizeOfTheDefaultModeIsTheOneThatCountsNotTheUis() {
        // The UI drawn at 1080p on a display whose default mode is 4K
        val display = Shadow.extract<ShadowDisplay>(ShadowDisplay.getDefaultDisplay())
        display.setRealWidth(1920)
        display.setRealHeight(1080)
        UhdHelper.updateDefaultModeSize(DisplayHolder.Mode(0, 3840, 2160, 60f))
        askFor(UHD_60)

        UhdHelper.updatePreferredDisplayModeId(window, UHD_24)
        assertEquals(24f, window.attributes.preferredRefreshRate, 0f)

        UhdHelper.updatePreferredDisplayModeId(window, FHD_24)
        assertEquals(0f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    @Config(sdk = [33])
    fun beforeAndroid14TheRateIsLeftAsItWas() {
        askFor(UHD_60)

        UhdHelper.updatePreferredDisplayModeId(window, UHD_24)
        UhdHelper.syncPreferredRefreshRate(window)

        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(0f, window.attributes.preferredRefreshRate, 0f)
    }

    private fun askFor(modeId: Int) {
        val params = window.attributes
        params.preferredDisplayModeId = modeId
        window.setAttributes(params)
    }

    private companion object {
        private const val UHD_60 = 1
        private const val UHD_24 = 2
        private const val FHD_24 = 3
        private const val UHD_23_976 = 4

        private fun mode(id: Int, width: Int, height: Int, refreshRate: Float): Display.Mode {
            val constructor = Display.Mode::class.java.getDeclaredConstructor(Int::class.java, Int::class.java, Int::class.java, Float::class.java)
            constructor.isAccessible = true
            return constructor.newInstance(id, width, height, refreshRate)
        }
    }
}
