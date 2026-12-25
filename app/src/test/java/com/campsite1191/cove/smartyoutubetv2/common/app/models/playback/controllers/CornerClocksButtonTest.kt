package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerClockDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.manager.PlayerUI
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The clocks button of the player turns the auto-hide of the top right corner clocks on or off for the video playing: the next
 * video starts with the setting again, the same one reloaded keeps the choice.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CornerClocksButtonTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).onAccountChanged(null) // the anonymous account
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        PlayerClockDataEntryPoint.from(RuntimeEnvironment.getApplication()).isAutoHideEnabled = false
    }

    @Test
    fun click_turnsTheAutoHideOn() {
        val controller = TestController(video("dQw4w9WgXcQ"))

        controller.onButtonClicked(R.id.action_clocks, PlayerUI.BUTTON_OFF)

        assertTrue(controller.player.clocksAutoHide!!)
        assertEquals(PlayerUI.BUTTON_ON, controller.player.buttonStates[R.id.action_clocks]!!)
    }

    @Test
    fun secondClick_turnsItOffAgain() {
        val controller = TestController(video("dQw4w9WgXcQ"))

        controller.onButtonClicked(R.id.action_clocks, PlayerUI.BUTTON_OFF)
        controller.onButtonClicked(R.id.action_clocks, PlayerUI.BUTTON_ON)

        assertFalse(controller.player.clocksAutoHide!!)
        assertEquals(PlayerUI.BUTTON_OFF, controller.player.buttonStates[R.id.action_clocks]!!)
    }

    @Test
    fun anotherVideo_startsWithTheSettingOff() {
        val controller = TestController(video("dQw4w9WgXcQ"))
        controller.onButtonClicked(R.id.action_clocks, PlayerUI.BUTTON_OFF)

        controller.onNewVideo(video("jNQXAC9IVRw"))

        assertFalse(controller.player.clocksAutoHide!!)
        assertEquals(PlayerUI.BUTTON_OFF, controller.player.buttonStates[R.id.action_clocks]!!)
    }

    @Test
    fun anotherVideo_startsWithTheSettingOn() {
        PlayerClockDataEntryPoint.from(RuntimeEnvironment.getApplication()).isAutoHideEnabled = true
        val controller = TestController(video("dQw4w9WgXcQ"))
        controller.onButtonClicked(R.id.action_clocks, PlayerUI.BUTTON_ON)

        controller.onNewVideo(video("jNQXAC9IVRw"))

        assertTrue(controller.player.clocksAutoHide!!)
        assertEquals(PlayerUI.BUTTON_ON, controller.player.buttonStates[R.id.action_clocks]!!)
    }

    @Test
    fun reload_keepsTheChoice() {
        val controller = TestController(video("dQw4w9WgXcQ"))
        controller.onButtonClicked(R.id.action_clocks, PlayerUI.BUTTON_OFF)

        controller.onNewVideo(video("dQw4w9WgXcQ"))

        assertTrue(controller.player.clocksAutoHide!!)
        assertEquals(PlayerUI.BUTTON_ON, controller.player.buttonStates[R.id.action_clocks]!!)
    }

    @Test
    fun otherButtons_leaveTheClocks() {
        val controller = TestController(video("dQw4w9WgXcQ"))

        controller.onButtonClicked(R.id.action_next_frame, PlayerUI.BUTTON_OFF)

        assertNull(controller.player.clocksAutoHide)
    }

    private class TestController(private val mVideo: Video) : PlayerUIController() {
        val player = RecordingPlayer()

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
        }

        override val playerProp: PlaybackView? get() = player.view

        override val videoProp: Video? get() = mVideo
    }

    /**
     * Keeps whether the clocks were last set to auto-hide (null: never set) and the button states set. Returns the defaults (false, 0, null)
     * for every other call.
     */
    private class RecordingPlayer {
        var clocksAutoHide: Boolean? = null
        val buttonStates = HashMap<Int, Int>()
        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf<Class<*>>(PlaybackView::class.java)
        ) { _, method, args ->
            when (method.name) {
                "updateCornerClocksAutoHide" -> clocksAutoHide = args[0] as Boolean
                "setButtonState" -> buttonStates[args[0] as Int] = args[1] as Int
            }

            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                Float::class.javaPrimitiveType -> 0f
                Double::class.javaPrimitiveType -> 0.0
                else -> null
            }
        } as PlaybackView
    }

    private companion object {
        private fun video(videoId: String): Video {
            val video = Video()
            video.videoId = videoId
            return video
        }
    }
}
