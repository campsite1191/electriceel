package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * What the video surface tells the display (see AutoFrameRateController#getFrameRateHint), as the player is given it at a load and
 * an apply (see AutoFrameRateController#updateHintAndBackend)
 */
@RunWith(RobolectricTestRunner::class)
class AutoFrameRateHintTest {
    private var savedAfrEnabled = false
    private var savedSkipShorts = false

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        savedAfrEnabled = getPlayerData().isAfrEnabled
        savedSkipShorts = getPlayerData().isSkipShortsEnabled
        getPlayerData().isSkipShortsEnabled = false
        // The display the app's AFR switches (one mode, 60 Hz, in Robolectric), read afresh: not as another test left it
        AutoFrameRateHelper.resetForTesting()
        AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() {
        getPlayerData().isAfrEnabled = savedAfrEnabled
        getPlayerData().isSkipShortsEnabled = savedSkipShorts
        // FIX: the shared state these tests leave (the display read) isn't left to the next tests
        AutoFrameRateHelper.resetForTesting()
    }

    /**
     * The app switches the display itself: on Android 12+ the surface tells the rate it stays in, only for a seamless switch
     */
    @Test
    @Config(sdk = [31])
    fun theAppsAfrTellsItsRateOnlyIfSeamless() {
        getPlayerData().isAfrEnabled = true

        assertEquals(VideoFrameRateHint.ofRate(60f, VideoFrameRateHint.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS), hint(LONG_MS))
    }

    /**
     * With the app's AFR off nothing is told, on any Android version: the playback is as it was before Surface#setFrameRate was used
     */
    @Test
    @Config(sdk = [31])
    fun withoutTheAppsAfrNothingIsToldOnAndroid11() {
        getPlayerData().isAfrEnabled = false

        assertNull(hint(LONG_MS))
        assertNull(hint(SHORT_MS))
    }

    @Test
    @Config(sdk = [31])
    fun withoutTheAppsAfrNothingIsToldOnAndroid12() {
        getPlayerData().isAfrEnabled = false

        assertNull(hint(LONG_MS))
        assertNull(hint(SHORT_MS))
    }

    /**
     * With the app's AFR off the player isn't even given a hint of none: nothing reaches the renderer or the surface
     */
    @Test
    @Config(sdk = [31])
    fun withoutTheAppsAfrThePlayerIsGivenNothing() {
        getPlayerData().isAfrEnabled = false
        val controller = TestController(LONG_MS)

        controller.updateHintAndBackend()
        controller.updateHintAndBackend()

        assertTrue(controller.hints.isEmpty())
    }

    /**
     * The AFR turned off after a hint was given: the hint is cleared once, then nothing more is given
     */
    @Test
    @Config(sdk = [31])
    fun aHintIsClearedOnceWhenTheAppsAfrIsTurnedOff() {
        getPlayerData().isAfrEnabled = true
        val controller = TestController(LONG_MS)
        controller.updateHintAndBackend()

        getPlayerData().isAfrEnabled = false
        controller.updateHintAndBackend()
        controller.updateHintAndBackend()

        assertEquals(2, controller.hints.size)
        assertEquals(
            VideoFrameRateHint.ofRate(60f, VideoFrameRateHint.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS),
            controller.hints[0]
        )
        assertNull(controller.hints[1])
    }

    /**
     * Audit 3: a card's preview (see BasePlayerController#isEmbedPlayer) isn't given a hint of none: its clear stood for the player's,
     * whose surface, kept with its activity, told the frame rate of before on
     */
    @Test
    @Config(sdk = [31])
    fun aCardPreviewDoesntClearThePlayersHint() {
        getPlayerData().isAfrEnabled = true
        val controller = TestController(LONG_MS)
        controller.updateHintAndBackend()

        controller.isEmbed = true
        controller.updateHintAndBackend()

        assertEquals(1, controller.hints.size)

        // The player's next video without the app's AFR: its hint cleared
        controller.isEmbed = false
        getPlayerData().isAfrEnabled = false
        controller.updateHintAndBackend()

        assertEquals(2, controller.hints.size)
        assertNull(controller.hints[1])
    }

    /**
     * @return the hint the player was given, null for none (or none given)
     */
    private fun hint(durationMs: Long): VideoFrameRateHint? {
        val controller = TestController(durationMs)
        controller.updateHintAndBackend()

        return if (controller.hints.isEmpty()) null else controller.hints[controller.hints.size - 1]
    }

    private fun getPlayerData(): PlayerData = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private class TestController(durationMs: Long) : AutoFrameRateController() {
        /**
         * The hints given to the player, in order
         */
        val hints = ArrayList<VideoFrameRateHint?>()
        var isEmbed = false
        private val playerView: PlaybackView

        init {
            setAltContext(RuntimeEnvironment.getApplication())
            playerView = player(durationMs, hints)
        }

        override fun getPlayer(): PlaybackView = playerView

        override fun isEmbedPlayer(): Boolean = isEmbed
    }

    companion object {
        private const val LONG_MS = 10 * 60_000L
        private const val SHORT_MS = 45_000L
        private const val TOO_SHORT_MS = 20_000L
    }
}

private fun player(durationMs: Long, hints: MutableList<VideoFrameRateHint?>): PlaybackView {
    val video = Video()
    val format = Proxy.newProxyInstance(
        FormatItem::class.java.classLoader,
        arrayOf(FormatItem::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "getWidth" -> 1920
            "getHeight" -> 1080
            "getFrameRate" -> 24f
            "getType" -> FormatItem.TYPE_VIDEO
            else -> defaultValue(method.returnType)
        }
    } as FormatItem

    return Proxy.newProxyInstance(
        PlaybackView::class.java.classLoader,
        arrayOf(PlaybackView::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getVideo" -> video

            "getDurationMs" -> durationMs

            "getVideoFormat" -> format

            "setVideoFrameRateHint" -> {
                hints.add(args[0] as VideoFrameRateHint?)
                null
            }

            else -> defaultValue(method.returnType)
        }
    } as PlaybackView
}

private fun defaultValue(type: Class<*>): Any? = when (type) {
    Boolean::class.javaPrimitiveType -> false
    Int::class.javaPrimitiveType -> 0
    Long::class.javaPrimitiveType -> 0L
    Float::class.javaPrimitiveType -> 0f
    Double::class.javaPrimitiveType -> 0.0
    else -> null
}
