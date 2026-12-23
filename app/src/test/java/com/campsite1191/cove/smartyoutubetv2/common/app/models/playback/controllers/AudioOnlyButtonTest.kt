package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import com.campsite1191.cove.playback.models.manager.PlayerUI
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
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
import java.lang.reflect.Proxy

/**
 * The audio only button of the player turns the video track off for every video, till it's pressed again: the format chosen in the
 * settings stays, and is the one the video plays in again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AudioOnlyButtonTest {
    private var savedAfrEnabled = false

    @Before
    fun setUp() {
        savedAfrEnabled = getData().isAfrEnabled
        reset()
    }

    @After
    fun tearDown() {
        reset()
        getData().setAfrEnabled(savedAfrEnabled)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun click_turnsTheVideoOff() {
        getData().setFormat(AV1_FHD)
        val controller = TestController()

        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_OFF)

        assertTrue(getData().isVideoOff)
        assertEquals(AV1_FHD, getData().getSavedVideoFormat())
        assertTrue(controller.recordingPlayer.lastFormat().isDefault)
        assertEquals(FormatItem.TYPE_VIDEO, controller.recordingPlayer.lastFormat().type)
        assertEquals(PlayerUI.BUTTON_ON, controller.recordingPlayer.buttonStates[R.id.action_audio_only])
    }

    @Test
    fun secondClick_selectsByPolicyAgain() {
        val controller = TestController()

        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_OFF)
        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_ON)

        assertFalse(getData().isVideoOff)
        // No format picked for this video: the policy ranking applies (see PlayerUIController#applyAudioOnly)
        assertTrue(controller.recordingPlayer.policySelected)
        assertEquals(PlayerUI.BUTTON_OFF, controller.recordingPlayer.buttonStates[R.id.action_audio_only])
    }

    /**
     * A format picked in the player for the video playing (e.g. with a preset on) is the one it plays in again
     */
    @Test
    fun secondClick_playsTheFormatPickedForTheVideo() {
        getData().setFormat(AV1_FHD)
        val controller = TestController()
        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_OFF)
        getData().setTempVideoFormat(FormatItem.VIDEO_HD_AVC_30)

        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_ON)

        assertEquals(FormatItem.VIDEO_HD_AVC_30, controller.recordingPlayer.lastFormat())
    }

    /**
     * The next video, or the player opened again, shows the button on: it's read from the settings
     */
    @Test
    fun videoLoaded_showsTheButtonOn() {
        getData().setVideoOff(true)
        val controller = TestController()

        controller.onVideoLoaded(Video())

        assertEquals(PlayerUI.BUTTON_ON, controller.recordingPlayer.buttonStates[R.id.action_audio_only])
    }

    /**
     * No frames to match: the AFR goes back to the original mode, and clears the surface's frame rate
     */
    @Test
    fun click_withTheAfr_appliesItForNoVideo() {
        getData().setAfrEnabled(true)
        val controller = TestController()

        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_OFF)

        assertEquals(1, controller.afr.applies)
    }

    @Test
    fun click_withTheAfrOff_leavesTheDisplay() {
        getData().setAfrEnabled(false)
        val controller = TestController()

        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_OFF)

        assertEquals(0, controller.afr.applies)
    }

    /**
     * The video track isn't back yet: the AFR is applied once it is (see AutoFrameRateController#onTrackChanged)
     */
    @Test
    fun secondClick_leavesTheAfrToTheTrack() {
        getData().setAfrEnabled(true)
        val controller = TestController()
        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_OFF)

        controller.onButtonClicked(R.id.action_audio_only, PlayerUI.BUTTON_ON)

        assertEquals("the click before's only", 1, controller.afr.applies)
    }

    @Test
    fun otherButtons_leaveTheVideo() {
        val controller = TestController()

        controller.onButtonClicked(R.id.action_next_frame, PlayerUI.BUTTON_OFF)

        assertFalse(getData().isVideoOff)
        assertTrue(controller.recordingPlayer.formats.isEmpty())
    }

    private fun reset() {
        val data = getData()
        data.setAfrEnabled(false)
        data.setVideoOff(false)
        data.setFormat(FormatItem.VIDEO_HD_AVC_30)
        data.setTempVideoFormat(null)
    }

    private fun getData(): PlayerData = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private class TestController : PlayerUIController() {
        val recordingPlayer = RecordingPlayer()
        val afr = RecordingAfr()

        init {
            setAltContext(RuntimeEnvironment.getApplication())
        }

        override fun getPlayer(): PlaybackView = recordingPlayer.view

        override fun <T : PlayerEventListener> getController(clazz: Class<T>): T? =
            if (clazz == AutoFrameRateController::class.java) clazz.cast(afr) else null
    }

    /**
     * Counts the applies of the AFR (see AutoFrameRateController#applyAfr)
     */
    private class RecordingAfr : AutoFrameRateController() {
        var applies = 0

        override fun applyAfr() {
            applies++
        }
    }

    /**
     * Keeps the formats and the button states set. Returns the defaults (false, 0, null) for every other call.
     */
    private class RecordingPlayer {
        val formats = ArrayList<FormatItem>()
        val buttonStates = HashMap<Int, Int>()
        var policySelected = false
        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf(PlaybackView::class.java)
        ) { _, method, args ->
            when (method.name) {
                "setFormat" -> formats.add(args[0] as FormatItem)
                "selectVideoByPolicy" -> policySelected = true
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

        fun lastFormat(): FormatItem = formats[formats.size - 1]
    }

    companion object {
        private val AV1_FHD: FormatItem = ExoFormatItem.fromVideoSpec("1920,1080,60,av01", false)!!
    }
}
