package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val DURATION_MS = 2L * 60 * 60 * 1_000 // two hours of the stream kept
private const val LIVE_ID = "jfKfPfyJRdk"
private const val OTHER_LIVE_ID = "4xDzrJKXOOY"

/**
 * "Play from start" of a live stream opens the start of what the stream keeps, not the live edge.
 * https://github.com/yuliskov/SmartTube/issues/6166
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayFromStartTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        stateService().clear()
    }

    @After
    fun tearDown() {
        stateService().clear()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun liveStream_opensAtTheLiveEdge() {
        val live = live(LIVE_ID)
        val controller = TestStateController()

        controller.open(live)

        assertTrue("position ${controller.player.positionMs}", controller.player.positionMs > DURATION_MS - 60_000)
    }

    @Test
    fun liveStream_playFromStart_opensAtTheStart() {
        val live = live(LIVE_ID)
        val controller = TestStateController()

        controller.open(playFromStart(live))

        assertEquals(VideoStateController.START_POSITION_MS, controller.player.positionMs)
    }

    @Test
    fun liveStream_playFromStart_isntPulledBackToTheLiveEdgeOnPlay() {
        val controller = TestStateController()
        // Another live stream watched at the live edge: playback keeps up with the live edge from now on
        controller.open(live(OTHER_LIVE_ID))
        controller.onBuffering()
        controller.onPlay()

        controller.open(playFromStart(live(LIVE_ID)))
        controller.onBuffering()
        controller.onPlay()

        assertEquals(VideoStateController.START_POSITION_MS, controller.player.positionMs)
    }

    @Test
    fun liveStream_playFromStart_isOneShot() {
        val live = live(LIVE_ID)
        val controller = TestStateController()
        controller.open(playFromStart(live))

        controller.open(live)

        assertTrue("position ${controller.player.positionMs}", controller.player.positionMs > DURATION_MS - 60_000)
    }

    private fun live(videoId: String): Video = Video().apply {
        this.videoId = videoId
        isLive = true
    }

    /**
     * What the "Play from start" item of the video menu does before it opens the video
     */
    private fun playFromStart(video: Video): Video {
        stateService().save(State(video, 0L))
        video.pendingPosMs = VideoStateController.START_POSITION_MS
        return video
    }

    private fun stateService(): VideoStateService = VideoStateServiceEntryPoint.from(RuntimeEnvironment.getApplication())

    private class TestStateController : VideoStateController() {
        val player = RecordingPlayer()
        private var currentVideo: Video? = null

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
        }

        override val playerProp: PlaybackView get() = player.view

        override val videoProp: Video? get() = currentVideo

        /**
         * The player's calls when a video is opened: the new video, then the loaded stream
         */
        fun open(video: Video) {
            onNewVideo(video)
            currentVideo = video
            player.positionMs = 0
            onVideoLoaded(video)
        }
    }

    /**
     * A live stream of [DURATION_MS], the position at the last one set. Returns the defaults (false, 0, null) for
     * every other call.
     */
    private class RecordingPlayer {
        var positionMs = 0L

        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf(PlaybackView::class.java)
        ) { _, method, args ->
            when (method.name) {
                "updatePositionMs", "updateResumePositionMs" -> { // a resume (see ExoPlayerController#setResumePositionMs)
                    positionMs = args[0] as Long
                    null
                }

                "getPositionMsValue" -> positionMs

                "getDurationMsValue" -> DURATION_MS

                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    Double::class.javaPrimitiveType -> 0.0
                    else -> null
                }
            }
        } as PlaybackView
    }
}
