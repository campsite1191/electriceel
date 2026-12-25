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
 * 9:25 of the stream since it began: the end of its window, as a SABR live stream's is by the clock (PlaybackController#getDurationMs)
 */
private const val DURATION_MS = 565_000L
private const val LIVE_ID = "-BwLZBMKW4g"

/**
 * A live stream that has caught up with the end of its window goes back to the live position on buffering, but not before its start
 * has played, where restorePosition has just placed it, nor when the live position is the end itself (the buffer on streams off): each
 * such seek cancelled the loads in flight (2M1DY5CD -BwLZBMKW4g: three seeks to the end in its first second, 4961 ms; MD8RQZM2: 6
 * live starts with 2-3 each)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LiveEndSeekTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        stateService.clear()
    }

    @After
    fun tearDown() {
        stateService.clear()
        getTweaksData().isBufferOnStreamsDisabled = false
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * 2M1DY5CD -BwLZBMKW4g: placed at the end, then sent to the end again 26 ms later (the clock's end 26 ms on) and 1020 ms later
     * (994 ms after that, still within a second of it: the position stands still while it buffers)
     */
    @Test
    fun aStartAtTheEndWithoutTheBufferIsntSentThereAgainWhileItBuffers() {
        getTweaksData().isBufferOnStreamsDisabled = true
        val controller = TestStateController()

        controller.open(live())
        assertEquals(DURATION_MS, controller.player.positionMs)
        assertEquals(1, controller.player.seeks)

        controller.player.durationMs += 26
        controller.onBuffering()
        controller.player.durationMs += 994
        controller.onBuffering()

        assertEquals(1, controller.player.seeks)
        assertEquals(DURATION_MS, controller.player.positionMs)
    }

    /**
     * Played and caught up with the end: without the buffer there's no live position behind it to go back to, and the end as it is
     * by now is ahead
     */
    @Test
    fun aPlayedStreamAtTheEndWithoutTheBufferIsntSentToTheEnd() {
        getTweaksData().isBufferOnStreamsDisabled = true
        val controller = TestStateController()
        controller.open(live())
        controller.onPlay()
        val seeks = controller.player.seeks

        controller.player.durationMs += 500
        controller.onBuffering()

        assertEquals(seeks, controller.player.seeks)
        assertEquals(DURATION_MS, controller.player.positionMs)
    }

    /**
     * The live position before the start plays is where restorePosition (here, a time code) placed it, even at the end
     */
    @Test
    fun aStartPlacedAtTheEndIsntMovedBeforeItPlays() {
        val controller = TestStateController()
        val live = live()
        live.pendingPosMs = DURATION_MS - 500

        controller.open(live)
        val seeks = controller.player.seeks
        controller.onBuffering()

        assertEquals(seeks, controller.player.seeks)
        assertEquals(DURATION_MS - 500, controller.player.positionMs)
    }

    /**
     * As before: played and caught up with the end, it goes back to the live position, the buffer behind the end
     */
    @Test
    fun aPlayedStreamAtTheEndGoesBackToTheLivePosition() {
        val controller = TestStateController()
        controller.open(live())
        controller.onPlay()

        controller.player.positionMs = DURATION_MS - 500
        controller.onBuffering()

        assertEquals(DURATION_MS - LiveEdge.getBufferMs(false), controller.player.positionMs)
    }

    /**
     * JKNY4QKW 19:27:52: a live restore 15.9 s before the end decoded 132 frames in 3.8 s to its place. Restored in the window, it's a
     * resume from the keyframe before; joined at the live position, it goes to the start of a segment, a keyframe already.
     */
    @Test
    fun aLiveRestoreInTheWindowIsAResumeAJoinIsnt() {
        val video = live()
        stateService.save(VideoStateService.State(video, 310_000, DURATION_MS, 1.0f))
        val controller = TestStateController()

        controller.open(video)

        assertEquals(310_000, controller.player.positionMs)
        assertEquals(1, controller.player.resumes)

        stateService.clear()
        val joined = TestStateController()

        joined.open(live())

        assertEquals(0, joined.player.resumes)
        assertEquals(1, joined.player.seeks)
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
     * A live stream whose window ends at durationMs, the position at the last one set, the seeks counted. Returns the defaults
     * (false, 0, null) for every other call.
     */
    private class RecordingPlayer {
        var positionMs = 0L
        var durationMs = DURATION_MS
        var seeks = 0

        /**
         * The seeks that were resumes (see ExoPlayerController#setResumePositionMs)
         */
        var resumes = 0

        val view: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf(PlaybackView::class.java)
        ) { _, method, args ->
            when (method.name) {
                "updateResumePositionMs" -> { // a resume (see ExoPlayerController#setResumePositionMs)
                    resumes++
                    positionMs = args?.get(0) as Long
                    seeks++
                    null
                }

                "updatePositionMs" -> {
                    positionMs = args?.get(0) as Long
                    seeks++
                    null
                }

                "getPositionMsValue" -> positionMs

                "getDurationMsValue" -> durationMs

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
