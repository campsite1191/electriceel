package com.campsite1191.cove.playback.autoframerate

import android.app.Activity
import android.view.Display
import android.view.Window
import android.view.WindowManager

import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.playback.autoframerate.internal.DisplaySyncHelper
import com.campsite1191.cove.playback.autoframerate.internal.UhdHelper

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowDisplay
import org.robolectric.shadows.ShadowDisplayManager

import java.lang.reflect.Constructor

/**
 * The video's mode kept after the player by the app's other screens (see ModeSyncManager#keepMode)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModeSyncManagerTest {
    private lateinit var manager: ModeSyncManager
    private lateinit var browse: Activity
    private lateinit var player: Activity

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        val display: ShadowDisplay = Shadow.extract(ShadowDisplay.getDefaultDisplay())
        display.setRealWidth(3840)
        display.setRealHeight(2160)
        setModes(mode(0, 3840, 2160, 60f), mode(1, 3840, 2160, 60f), mode(2, 3840, 2160, 24f))
        manager = ModeSyncManager.instance()
        browse = Robolectric.buildActivity(Activity::class.java).setup().get()
        player = Robolectric.buildActivity(Activity::class.java).setup().get()
        manager.register(browse)
    }

    @After
    fun tearDown() {
        manager.clearKeptMode()
        manager.unregister(browse)
        AutoFrameRateHelper.resetForTesting()
    }

    @Test
    fun theOtherScreensAskForTheKeptModeAndItsRate() {
        manager.keepMode(UHD_24)

        assertEquals(2, browse.window.attributes.preferredDisplayModeId)
        assertEquals(24f, browse.window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun thePlayersWindowIsLeftToTheAfr() {
        manager.keepMode(UHD_24)
        manager.clearKeptMode()

        assertEquals(0, player.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun clearedTheScreensAskForNoModeAgain() {
        manager.keepMode(UHD_24)
        manager.clearKeptMode()

        val window: Window = browse.window
        assertEquals(0, window.attributes.preferredDisplayModeId)
        assertEquals(0f, window.attributes.preferredRefreshRate, 0f)
        assertFalse(manager.isKeepingMode())
    }

    @Test
    fun aScreenOpenedLaterAsksForTheKeptMode() {
        manager.keepMode(UHD_24)
        val search = Robolectric.buildActivity(Activity::class.java).setup().get()

        manager.register(search)

        assertEquals(2, search.window.attributes.preferredDisplayModeId)
        manager.unregister(search)
    }

    @Test
    fun theModeIsAskedForByItsIdNow() {
        // The display gave its modes other ids (e.g. the HDMI link made again)
        setModes(mode(0, 3840, 2160, 60f), mode(5, 3840, 2160, 60f), mode(9, 3840, 2160, 24f))

        manager.keepMode(UHD_24)

        assertEquals(9, browse.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun aModeNoLongerListedIsntAskedFor() {
        setModes(mode(0, 3840, 2160, 60f), mode(1, 3840, 2160, 60f))

        manager.keepMode(UHD_24)

        assertEquals(0, browse.window.attributes.preferredDisplayModeId)
    }

    /**
     * A new player asks for the kept mode till the AFR asks for the video's: it took the display back to the default mode first
     */
    @Test
    fun aNewPlayerStartsOnTheKeptMode() {
        manager.keepMode(UHD_24)

        manager.startPlayer(player)

        assertEquals(2, player.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun aPlayerAskingForAModeIsLeftToTheAfr() {
        manager.keepMode(UHD_24)
        val params: WindowManager.LayoutParams = player.window.attributes
        params.preferredDisplayModeId = 1
        player.window.attributes = params

        manager.startPlayer(player)

        assertEquals(1, player.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun aNewPlayerWithNothingKeptAsksForNoMode() {
        manager.startPlayer(player)

        assertEquals(0, player.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun aDestroyedScreenIsLetGo() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        manager.register(controller.get())
        controller.destroy()

        manager.keepMode(UHD_24) // no error
    }

    /**
     * The kept mode let go (e.g. the option turned off in the settings), the display goes back by itself: a player opened meanwhile
     * doesn't save the kept mode as the original (see DisplaySyncHelper#saveOriginalState)
     */
    @Test
    fun theKeptModeLetGoIsTheDisplayGoingBack() {
        AutoFrameRateHelper.resetForTesting()
        manager.keepMode(UHD_24)
        assertEquals(0L, getGoingBackMs())

        manager.clearKeptMode()

        assertTrue(getGoingBackMs() > 0)
    }

    /**
     * A link opens a video in the player still holding the last video's mode: with a mode kept, the window asks for that one, the mode
     * the display is in, not for none (the system's mode, then the video's)
     */
    @Test
    fun aReleasedPlayerAsksForTheKeptMode() {
        manager.keepMode(UHD_24)
        setWindowMode(player, 1)

        assertTrue(AutoFrameRateHelperEntryPoint.from(player).releaseMode(player))

        assertEquals(2, player.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun aPlayerAskingForTheKeptModeHasNothingToRelease() {
        manager.keepMode(UHD_24)
        setWindowMode(player, 2)

        assertFalse(AutoFrameRateHelperEntryPoint.from(player).releaseMode(player))

        assertEquals(2, player.window.attributes.preferredDisplayModeId)
    }

    @Test
    fun aReleasedPlayerWithNothingKeptAsksForNoMode() {
        setWindowMode(player, 1)

        assertTrue(AutoFrameRateHelperEntryPoint.from(player).releaseMode(player))

        assertEquals(0, player.window.attributes.preferredDisplayModeId)
    }

    /**
     * A refresh rate the user skips isn't kept, nor one below the lowest kept
     */
    @Test
    fun aSkippedRefreshRateIsntKept() {
        assertTrue(ModeSyncManager.isKeptRate(24f, 0, emptyList()))
        assertFalse(ModeSyncManager.isKeptRate(24f, 0, listOf(24_000)))
        assertTrue(ModeSyncManager.isKeptRate(24f, 0, listOf(23_976)))
        assertFalse(ModeSyncManager.isKeptRate(24f, 30, emptyList()))
    }

    @Test
    fun aKeptModeOfARateSkippedIsLetGo() {
        manager.keepMode(UHD_24)

        manager.clearKeptModeIfNotKept(0, listOf(47_952))
        assertTrue(manager.isKeepingMode())

        manager.clearKeptModeIfNotKept(0, listOf(24_000))
        assertFalse(manager.isKeepingMode())
    }

    /**
     * As the AFR asks for it: with the refresh rate that stands for it (Android 14+, see UhdHelper#syncPreferredRefreshRate)
     */
    private fun setWindowMode(activity: Activity, modeId: Int) {
        UhdHelper.setWindowMode(activity.window, modeId)
    }

    private fun getGoingBackMs(): Long {
        val helperField = AutoFrameRateHelper::class.java.getDeclaredField("syncHelper")
        helperField.isAccessible = true
        val syncHelper = helperField.get(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()))
        val field = DisplaySyncHelper::class.java.getDeclaredField("goingBackMs")
        field.isAccessible = true
        return field.getLong(syncHelper)
    }

    private fun setModes(vararg modes: Display.Mode) {
        ShadowDisplayManager.setSupportedModes(Display.DEFAULT_DISPLAY, *modes)
    }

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

    private companion object {
        private val UHD_24 = Mode(2, 3840, 2160, 24f)
    }
}
