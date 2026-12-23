package com.campsite1191.cove.playback.autoframerate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

import android.view.Display

import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder
import com.campsite1191.cove.playback.autoframerate.internal.UhdHelper
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowDisplayManager

import java.lang.reflect.Constructor

/**
 * What the controller asks the helper of the display (see AutoFrameRateController#isPlayedEvenly, #getModesSignature)
 */
@RunWith(RobolectricTestRunner::class)
class AutoFrameRateHelperTest {
    private lateinit var helper: AutoFrameRateHelper

    @Before
    fun setUp() {
        AutoFrameRateHelper.resetForTesting()
        helper = AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() {
        AutoFrameRateHelper.resetForTesting()
    }

    @Test
    fun theFpsCorrectionMakes48TheNtscRate() {
        assertEquals(UhdHelper.NTSC_48, AutoFrameRateHelper.getCorrectedFrameRate(48f, true), 0f)
        assertEquals(48f, AutoFrameRateHelper.getCorrectedFrameRate(48f, false), 0f)
    }

    @Test
    fun aVideoOfTheDisplaysCadenceIsPlayedEvenly() {
        display(60f)

        assertTrue("2 refreshes a frame", helper.isPlayedEvenly(format(30)))
        assertTrue(helper.isPlayedEvenly(format(60)))
        assertFalse("3:2", helper.isPlayedEvenly(format(24)))
        assertFalse(helper.isPlayedEvenly(null))
    }

    @Test
    fun theFpsCorrectionCountsForTheCadence() {
        display(UhdHelper.NTSC_60)

        assertFalse("30 on 59.94 Hz: a frame held a refresh more each 33 s", helper.isPlayedEvenly(format(30)))

        helper.setFpsCorrectionEnabled(true)

        assertTrue(helper.isPlayedEvenly(format(30)))
    }

    @Test
    fun with48FpsCorrectedTheNtscModeIsPlayedEvenly() {
        display(UhdHelper.NTSC_48)
        helper.setFpsCorrectionEnabled(true)

        assertTrue(helper.isPlayedEvenly(format(48)))
    }

    @Test
    fun theModesSignatureIsOfTheModesLastRead() {
        assertNull("none read yet", helper.getModesSignature())

        display(60f)
        helper.isSupported()
        val signature = helper.getModesSignature()

        assertNotNull(signature)

        // Another display (e.g. another TV on the HDMI): its modes
        ShadowDisplayManager.setSupportedModes(Display.DEFAULT_DISPLAY, mode(0, 3840, 2160, 60f), mode(1, 3840, 2160, 24f))

        assertEquals("not read again by the checks", signature, helper.getModesSignature())

        helper.isSupported()

        assertNotEquals(signature, helper.getModesSignature())
    }

    @Test
    fun theDefaultModesSizeIsForgottenWithTheInstance() {
        UhdHelper.setDefaultModeSize(DisplayHolder.Mode(0, 3840, 2160, 60f))

        AutoFrameRateHelper.resetForTesting()

        val width = UhdHelper::class.java.getDeclaredField("defaultModeWidth")
        width.isAccessible = true
        assertEquals(0, width.getInt(null))
    }

    /**
     * The display in a 1080p mode of the rate, id 0 as Robolectric's
     */
    private fun display(refreshRate: Float) {
        ShadowDisplayManager.setSupportedModes(Display.DEFAULT_DISPLAY, mode(0, 1920, 1080, refreshRate))
    }

    private fun format(frameRate: Int): ExoFormatItem? =
        ExoFormatItem.fromVideoSpec("1920,1080,$frameRate,avc1", false)

    private fun mode(id: Int, width: Int, height: Int, refreshRate: Float): Display.Mode {
        val constructor: Constructor<Display.Mode> = Display.Mode::class.java.getDeclaredConstructor(
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Float::class.javaPrimitiveType
        )
        constructor.isAccessible = true
        return constructor.newInstance(id, width, height, refreshRate)
    }
}
