package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

private val OPUS_DRC: FormatItem = audio("251", "opus", 160_000, true)
private val AAC: FormatItem = audio("140", "mp4a.40.2", 128_000, false)

/**
 * The audio format picked in the player is for that video only. The other videos play the one of the settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PerVideoAudioFormatTest {
    @Before
    fun setUp() {
        reset()
    }

    @After
    fun tearDown() {
        reset()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun formatPicked_isNotSaved() {
        getPlayerData().setFormat(AAC)
        val controller = TestHQController()

        controller.select(OPUS_DRC)

        assertSame(OPUS_DRC, controller.player.audioFormat)
        assertSame(OPUS_DRC, getPlayerData().tempAudioFormat)
        assertEquals(AAC, getPlayerData().getFormat(FormatItem.TYPE_AUDIO))
    }

    @Test
    fun formatPicked_turnsTheSoundOn() {
        getPlayerData().setSoundOff(true)
        val controller = TestHQController()

        controller.select(OPUS_DRC)

        assertFalse(getPlayerData().isSoundOff)
    }

    @Test
    fun reload_keepsTheFormatPicked() {
        val controller = TestStateController(video("dQw4w9WgXcQ"))
        getPlayerData().setTempAudioFormat(OPUS_DRC)

        controller.onNewVideo(video("dQw4w9WgXcQ"))

        assertSame(OPUS_DRC, getPlayerData().tempAudioFormat)
    }

    @Test
    fun anotherVideo_dropsTheFormatPicked() {
        val controller = TestStateController(video("dQw4w9WgXcQ"))
        getPlayerData().setTempAudioFormat(OPUS_DRC)

        controller.onNewVideo(video("jNQXAC9IVRw"))

        assertNull(getPlayerData().tempAudioFormat)
    }

    @Test
    fun engineRestart_restoresTheFormatPicked() {
        getPlayerData().setFormat(AAC)
        val controller = TestStateController(video("dQw4w9WgXcQ"))
        getPlayerData().setTempAudioFormat(OPUS_DRC)

        controller.onSourceChanged(controller.getVideo())

        assertSame(OPUS_DRC, controller.player.audioFormat)
    }

    @Test
    fun soundOff_winsOverTheFormatPicked() {
        val controller = TestStateController(video("dQw4w9WgXcQ"))
        getPlayerData().setTempAudioFormat(OPUS_DRC)
        getPlayerData().setSoundOff(true)

        controller.onSourceChanged(controller.getVideo())

        assertTrue(controller.player.audioFormat!!.isDefault)
    }

    @Test
    fun nothingPicked_selectsByPolicy() {
        val controller = TestStateController(video("dQw4w9WgXcQ"))

        controller.onSourceChanged(controller.getVideo())

        assertTrue(controller.player.policySelected)
    }

    private fun video(videoId: String): Video {
        val video = Video()
        video.videoId = videoId
        return video
    }

    private fun reset() {
        val data = getPlayerData()
        data.setSoundOff(false)
        data.setFormat(FormatItem.AUDIO_51_EC3)
        data.setTempAudioFormat(null)
    }

    private fun getPlayerData(): PlayerData = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private class TestHQController : HQDialogController() {
        val player = RecordingPlayer()

        init {
            setAltContext(RuntimeEnvironment.getApplication())
        }

        override fun getPlayer(): PlaybackView = player.view

        /**
         * Picked in the Audio formats of the player
         */
        fun select(format: FormatItem) {
            val select = HQDialogController::class.java.getDeclaredMethod("selectFormatOption", OptionItem::class.java)
            select.isAccessible = true
            select.invoke(this, UiOptionItem.from(format) {})
        }
    }

    private class TestStateController(private val video: Video) : VideoStateController() {
        val player = RecordingPlayer()

        init {
            player.video = video
            setAltContext(RuntimeEnvironment.getApplication())
        }

        override fun getPlayer(): PlaybackView = player.view

        override fun getVideo(): Video = video
    }

    /**
     * Keeps the last audio format set. Returns the defaults (false, 0, null) for every other call.
     */
    private class RecordingPlayer {
        var audioFormat: FormatItem? = null
        var video: Video? = null
        var policySelected = false

        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf<Class<*>>(PlaybackView::class.java)
        ) { _, method, args ->
            when {
                "setFormat" == method.name && args!![0] is FormatItem && (args[0] as FormatItem).type == FormatItem.TYPE_AUDIO -> {
                    audioFormat = args[0] as FormatItem
                    defaultValue(method.returnType)
                }
                "selectAudioByPolicy" == method.name -> {
                    policySelected = true
                    defaultValue(method.returnType)
                }
                "getVideo" == method.name -> video
                else -> defaultValue(method.returnType)
            }
        } as PlaybackView
    }
}

private fun audio(id: String, codecs: String, bitrate: Int, isDrc: Boolean): FormatItem =
    ExoFormatItem.from(
        FormatItem.TYPE_AUDIO, TrackSelectorManager.RENDERER_INDEX_AUDIO, id, codecs,
        -1, -1, -1f, "en", false, bitrate, isDrc, false
    )!!

private fun defaultValue(type: Class<*>): Any? = when (type) {
    Boolean::class.javaPrimitiveType -> false
    Int::class.javaPrimitiveType -> 0
    Long::class.javaPrimitiveType -> 0L
    Float::class.javaPrimitiveType -> 0f
    Double::class.javaPrimitiveType -> 0.0
    else -> null
}
