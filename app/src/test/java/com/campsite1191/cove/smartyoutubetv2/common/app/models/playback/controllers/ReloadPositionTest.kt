package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.listener.PlayerEngineEventListener
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.io.IOException
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val DURATION_MS = 1_972_000L
private const val VIDEO_ID = "9lKpEOEbr0U"

/**
 * A reload of a video stays where it was. Near its end it counted as ended, and the video played again from 0:00
 * (9lKpEOEbr0U, stalled at its end over DASH and reloaded)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ReloadPositionTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        stateService.clear()
    }

    @After
    fun tearDown() {
        stateService.clear()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * Saved as watched to the end: a second before it, where a stopped video is left
     */
    @Test
    fun aReloadAtTheEndStaysASecondBeforeIt() {
        val video = video()
        stateService.save(State(video, DURATION_MS, DURATION_MS, 1.0f))
        val controller = TestStateController()

        controller.open(reloaded(video))

        assertEquals(DURATION_MS - VideoLoaderController.STOP_BEFORE_END_MS, controller.player.positionMs)
    }

    @Test
    fun aReloadNearTheEndStaysThere() {
        val video = video()
        stateService.save(State(video, DURATION_MS - 2_500, DURATION_MS, 1.0f))
        val controller = TestStateController()

        controller.open(reloaded(video))

        assertEquals(DURATION_MS - 2_500, controller.player.positionMs)
    }

    /**
     * Opened, a video watched to its end starts again, as before. The reload's mark is gone after it's opened
     */
    @Test
    fun aWatchedVideoOpenedStartsFromTheBeginning() {
        val video = video()
        val controller = TestStateController()
        stateService.save(State(video, DURATION_MS, DURATION_MS, 1.0f))
        controller.open(reloaded(video))
        assertFalse(video.fromReload)

        stateService.save(State(video, DURATION_MS, DURATION_MS, 1.0f))
        controller.open(video)

        assertEquals(0L, controller.player.positionMs)
    }

    /**
     * EMSTDCVP #1: played 3 min, sent back to 0:00 by the user and paused there, and the network reload restored 2:54.4, the place saved
     * before the seek. Once it played, an error saves where it is, the start too.
     */
    @Test
    fun anErrorAfterItPlayedSavesTheStartTheUserWentBackTo() {
        val video = video()
        val controller = TestStateController()
        controller.open(video)
        controller.player.hasMedia = true
        controller.onPlay()
        stateService.save(State(video, 174_400L, DURATION_MS, 1.0f))
        controller.player.positionMs = 0

        controller.onEngineError(
            PlayerEngineEventListener.ERROR_TYPE_SOURCE,
            PlayerEngineEventListener.RENDERER_INDEX_UNKNOWN,
            IOException("Unable to connect")
        )

        assertEquals(0L, stateService.getByVideoId(VIDEO_ID)!!.positionMs)
    }

    /**
     * A start's error before it played keeps the resume point, as before
     */
    @Test
    fun anErrorOfAStartAtZeroKeepsTheResumePoint() {
        val video = video()
        val controller = TestStateController()
        controller.open(video)
        controller.player.hasMedia = true
        stateService.save(State(video, 174_400L, DURATION_MS, 1.0f))
        controller.player.positionMs = 0

        controller.onEngineError(
            PlayerEngineEventListener.ERROR_TYPE_SOURCE,
            PlayerEngineEventListener.RENDERER_INDEX_UNKNOWN,
            IOException("Unable to connect")
        )

        assertEquals(174_400L, stateService.getByVideoId(VIDEO_ID)!!.positionMs)
    }

    private fun video(): Video {
        val video = Video()
        video.videoId = VIDEO_ID
        return video
    }

    /**
     * What VideoLoaderController's reload does before it opens the video again
     */
    private fun reloaded(video: Video): Video {
        video.fromReload = true
        return video
    }

    private val stateService: VideoStateService
        get() = VideoStateServiceEntryPoint.from(RuntimeEnvironment.getApplication())

    private class TestStateController : VideoStateController() {
        val player = RecordingPlayer()
        private var video: Video? = null

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
        }

        override val playerProp: PlaybackView get() = player.view

        override val videoProp: Video? get() = video

        /**
         * The player's calls when a video is opened: the new video, then the loaded stream
         */
        fun open(video: Video) {
            onNewVideo(video)
            this.video = video
            player.positionMs = 0
            onVideoLoaded(video)
        }
    }

    /**
     * A video of [DURATION_MS], the position at the last one set. Returns the defaults (false, 0, null) for every other
     * call.
     */
    private class RecordingPlayer {
        var positionMs = 0L

        /**
         * Its stream is loaded (see PlaybackView#containsMedia): a position is saved
         */
        var hasMedia = false

        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf<Class<*>>(PlaybackView::class.java)
        ) { _, method, args ->
            when (method.name) {
                "updatePositionMs", "updateResumePositionMs" -> { // a resume (see ExoPlayerController#setResumePositionMs)
                    positionMs = args!![0] as Long
                    null
                }

                "getPositionMsValue" -> positionMs

                "getDurationMsValue" -> DURATION_MS

                "containsMedia" -> hasMedia

                else -> defaultValue(method.returnType)
            }
        } as PlaybackView
    }
}

private fun defaultValue(type: Class<*>): Any? = when (type) {
    Boolean::class.javaPrimitiveType -> false
    Int::class.javaPrimitiveType -> 0
    Long::class.javaPrimitiveType -> 0L
    Float::class.javaPrimitiveType -> 0f
    Double::class.javaPrimitiveType -> 0.0
    else -> null
}
