package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Two hours of the stream since it began: the end of its window
 */
private const val DURATION_MS = 2L * 60 * 60 * 1_000
private const val LIVE_ID = "jfKfPfyJRdk"

/**
 * The live indicator clicked (#135): a live stream behind its live position goes to it, as Next does, also when it was opened where
 * it was left ("Remember live stream position"). At the live position it stays where it is (Next would open the next video).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LiveButtonTest {
    private var isRememberLivePositionEnabled = false

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        stateService.clear()
        isRememberLivePositionEnabled = getTweaksData().isRememberPositionOfLiveVideosEnabled
    }

    @After
    fun tearDown() {
        stateService.clear()
        getTweaksData().isBufferOnStreamsDisabled = false
        getTweaksData().isRememberPositionOfLiveVideosEnabled = isRememberLivePositionEnabled
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun aStreamBehindItsLivePositionGoesToIt() {
        val controller = playing(live())
        controller.player.positionMs = DURATION_MS - 60_000

        controller.onLiveClicked()

        assertEquals(DURATION_MS - LiveEdge.getBufferMs(false), controller.player.positionMs)
    }

    /**
     * #135: the stream opened where it was left, ten minutes behind its live position
     */
    @Test
    fun aStreamOpenedWhereItWasLeftGoesToItsLivePosition() {
        getTweaksData().isRememberPositionOfLiveVideosEnabled = true
        val live = live()
        stateService.save(VideoStateService.State(live, DURATION_MS - 600_000, DURATION_MS))
        val controller = TestStateController()
        controller.open(live)
        assertEquals(DURATION_MS - 600_000, controller.player.positionMs)

        controller.onLiveClicked()

        assertEquals(DURATION_MS - LiveEdge.getBufferMs(false), controller.player.positionMs)
    }

    /**
     * Without the buffer on streams the live position is the end of the window itself
     */
    @Test
    fun aStreamBehindWithoutTheBufferGoesToTheEnd() {
        getTweaksData().isBufferOnStreamsDisabled = true
        val controller = playing(live())
        controller.player.positionMs = DURATION_MS - 60_000

        controller.onLiveClicked()

        assertEquals(DURATION_MS, controller.player.positionMs)
    }

    /**
     * The farthest behind the end that's still at the live position (see LiveEdge#isBehind): the indicator's dot is red, nothing to do
     */
    @Test
    fun aStreamAtItsLivePositionStaysWhereItIs() {
        val controller = playing(live())
        val positionMs = DURATION_MS - LiveEdge.getThresholdMs(false)
        controller.player.positionMs = positionMs
        val seeks = controller.player.seeks

        controller.onLiveClicked()

        assertEquals(seeks, controller.player.seeks)
        assertEquals(positionMs, controller.player.positionMs)
    }

    @Test
    fun aVideoThatIsntLiveStaysWhereItIs() {
        val video = live().apply { isLive = false }
        val controller = playing(video)
        controller.player.positionMs = DURATION_MS - 60_000
        val seeks = controller.player.seeks

        controller.onLiveClicked()

        assertEquals(seeks, controller.player.seeks)
        assertEquals(DURATION_MS - 60_000, controller.player.positionMs)
    }

    private fun playing(video: Video): TestStateController = TestStateController().apply {
        open(video)
        onPlay()
    }

    private fun live(): Video = Video().apply {
        videoId = LIVE_ID
        isLive = true
    }

    private val stateService: VideoStateService get() = VideoStateServiceEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getTweaksData(): PlayerTweaksData = PlayerTweaksDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private class TestStateController : VideoStateController() {
        val player = RecordingPlayer()
        private var video: Video? = null

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
        }

        override val playerProp: PlaybackView? get() = player.view

        override val videoProp: Video? get() = video

        /**
         * The player's calls when a video is opened: the new video, its source, then the loaded stream
         */
        fun open(video: Video) {
            onNewVideo(video)
            this.video = video
            player.positionMs = 0
            player.seeks = 0
            onSourceChanged(video)
            onVideoLoaded(video)
        }
    }

    /**
     * A stream whose window ends at [DURATION_MS], the position at the last one set, the seeks counted. Returns the defaults
     * (false, 0, null) for every other call.
     */
    private class RecordingPlayer {
        var positionMs = 0L
        var seeks = 0
        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf(PlaybackView::class.java)
        ) { _, method, args ->
            when (method.name) {
                "updatePositionMs", "updateResumePositionMs" -> { // a resume (see ExoPlayerController#setResumePositionMs)
                    positionMs = args?.get(0) as Long
                    seeks++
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
