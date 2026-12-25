package com.campsite1191.cove.playback.models.controllers

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.MusicAutoplayDataEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MembershipManager
import com.campsite1191.cove.manager.VideoCategoryManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.time.Duration
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val MUSIC_ID = "prefetchMusic"
private const val MUSIC_NEXT_ID = "prefetchMusicNext"
private const val VLOG_ID = "prefetchVlog"
private const val DURATION_MS = 600_000L

/**
 * The formats of the video the end opens by itself are fetched about 20 s before it (see VideoLoaderController#prefetchNextIfNeeded)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class NextVideoPrefetchTest {
    private var playbackMode = 0
    private var isMusicAutoplay = false
    private var musicPlaybackMode = 0

    @Before
    fun setUp() {
        val context = contextValue
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        // AppPrefs outlives the test, so do the saved values
        playbackMode = PlayerDataEntryPoint.from(context).playbackMode
        isMusicAutoplay = MusicAutoplayDataEntryPoint.from(context).isEnabled
        musicPlaybackMode = MusicAutoplayDataEntryPoint.from(context).musicPlaybackMode

        PlayerDataEntryPoint.from(context).playbackMode = PlayerConstants.PLAYBACK_MODE_ALL
        MusicAutoplayDataEntryPoint.from(context).isEnabled = false
        // No queue (it outlives a test): Close and Pause would go on to its next video
        Playlist.instance.clear()

        setCategory(MUSIC_ID, "Music")
        setCategory(MUSIC_NEXT_ID, "Music")
        setCategory(VLOG_ID, "People & Blogs")
    }

    @After
    fun tearDown() {
        val context = contextValue
        PlayerDataEntryPoint.from(context).playbackMode = playbackMode
        MusicAutoplayDataEntryPoint.from(context).isEnabled = isMusicAutoplay
        MusicAutoplayDataEntryPoint.from(context).musicPlaybackMode = musicPlaybackMode
        MediaServiceData.instance.dataApiKey = null
        Utils.mainHandler.removeCallbacksAndMessages(null)
        // Static: held for the cards' fetches ahead past the test otherwise
        getHeldNextVideoIdField().set(null, null)
    }

    /**
     * At 9:30 of 10:00 it waits for 9:40, then fetches the next video's once
     */
    @Test
    fun theNextVideosAreFetched20SecondsBeforeTheEnd() {
        val controller = PrefetchController(video("current"), video("next"), 570_000, 1.0f)

        controller.onPlay()
        idle(9_999)
        assertTrue(controller.fetched.isEmpty())

        idle(1)
        assertEquals(listOf("next"), controller.fetched)

        // Played on, sought, at another speed: fetched already
        controller.onSeekEnd()
        controller.onSpeedChanged(1.5f)
        idle(30_000)
        assertEquals(1, controller.fetched.size)
    }

    /**
     * The 20 s are of its media: at 2x, 10 s before its end in real time
     */
    @Test
    fun atTwiceTheSpeedItsHalfTheTime() {
        val controller = PrefetchController(video("current"), video("next"), 570_000, 2.0f)

        controller.onPlay()
        idle(4_999)
        assertTrue(controller.fetched.isEmpty())

        idle(1)
        assertEquals(listOf("next"), controller.fetched)
    }

    /**
     * A seek into the last 20 s fetches them at once
     */
    @Test
    fun aSeekNearTheEndFetchesThemAtOnce() {
        val controller = PrefetchController(video("current"), video("next"), 60_000, 1.0f)

        controller.onPlay()
        assertTrue(controller.fetched.isEmpty())

        controller.positionMs = 590_000
        controller.onSeekEnd()
        assertEquals(listOf("next"), controller.fetched)
    }

    /**
     * Paused: nothing's fetched till it plays again
     */
    @Test
    fun notWhilePaused() {
        val controller = PrefetchController(video("current"), video("next"), 590_000, 1.0f)
        controller.setPlaybackRunning(false)

        controller.onSeekEnd()
        idle(60_000)
        assertTrue(controller.fetched.isEmpty())
        assertEquals(590_000L, controller.positionNow())

        controller.setPlaybackRunning(true)
        controller.onPlay()
        assertEquals(listOf("next"), controller.fetched)
    }

    /**
     * The end doesn't open another video in these modes
     */
    @Test
    fun notWhenTheEndOpensNoVideo() {
        for (mode in intArrayOf(
            PlayerConstants.PLAYBACK_MODE_ONE,
            PlayerConstants.PLAYBACK_MODE_PAUSE,
            PlayerConstants.PLAYBACK_MODE_CLOSE,
            PlayerConstants.PLAYBACK_MODE_LIST
        )) {
            PlayerDataEntryPoint.from(contextValue).playbackMode = mode
            val controller = PrefetchController(video("current"), video("next"), 590_000, 1.0f)

            controller.onPlay()

            assertTrue("mode $mode", controller.fetched.isEmpty())
        }
    }

    /**
     * Close and Pause after each video go on with a video added to the queue
     */
    @Test
    fun closeAndPauseGoOnWithAQueuedVideo() {
        val current = video("current")
        val queued = video("queued")
        // Add to queue
        queued.isQueued = true
        val playlist = Playlist.instance
        playlist.add(current)
        playlist.add(queued)
        playlist.current = current

        for (mode in intArrayOf(PlayerConstants.PLAYBACK_MODE_PAUSE, PlayerConstants.PLAYBACK_MODE_CLOSE)) {
            PlayerDataEntryPoint.from(contextValue).playbackMode = mode
            val controller = PrefetchController(current, queued, 590_000, 1.0f)

            controller.onPlay()

            assertEquals("mode $mode", listOf("queued"), controller.fetched)
        }
    }

    /**
     * The queue keeps the videos played too: after Previous, its next one is the video played after it, which Close and Pause after
     * each video played on as if it was queued
     */
    @Test
    fun closeAndPauseStopBeforeAVideoPlayedBefore() {
        val current = video("current")
        val played = video("played")
        val playlist = Playlist.instance
        playlist.add(current)
        playlist.add(played)
        // Back to it with Previous
        playlist.current = current

        for (mode in intArrayOf(PlayerConstants.PLAYBACK_MODE_PAUSE, PlayerConstants.PLAYBACK_MODE_CLOSE)) {
            PlayerDataEntryPoint.from(contextValue).playbackMode = mode
            val controller = PrefetchController(current, played, 590_000, 1.0f)

            controller.onPlay()

            assertTrue("mode $mode", controller.fetched.isEmpty())
        }
    }

    /**
     * A live stream has no end to fetch ahead of, nor is a live stream fetched ahead
     */
    @Test
    fun notForALiveStream() {
        val live = video("live")
        live.isLive = true
        var controller = PrefetchController(live, video("next"), 590_000, 1.0f)
        controller.onPlay()
        assertTrue(controller.fetched.isEmpty())

        val liveNext = video("liveNext")
        liveNext.isLive = true
        controller = PrefetchController(video("current"), liveNext, 590_000, 1.0f)
        controller.onPlay()
        assertTrue(controller.fetched.isEmpty())
    }

    /**
     * Offline, or a poToken to make (its WebView runs on the main thread): the start of the video fetches them, as before
     */
    @Test
    fun notWhenTheFetchWouldNeedWhatsMissing() {
        val controller = PrefetchController(video("current"), video("next"), 590_000, 1.0f)
        controller.isAllowed = false

        controller.onPlay()

        assertTrue(controller.fetched.isEmpty())
    }

    /**
     * Music autoplay: a music video goes on in the mode of the music videos only to music. To another video the mode of the others
     * applies (here Pause after each video): the end opens nothing.
     */
    @Test
    fun aMusicVideoWithMusicAutoplayFetchesOnlyTheMusicAfterIt() {
        enableMusicAutoplay(PlayerConstants.PLAYBACK_MODE_PAUSE, PlayerConstants.PLAYBACK_MODE_ALL)

        val toMusic = PrefetchController(video(MUSIC_ID), video(MUSIC_NEXT_ID), 590_000, 1.0f)
        toMusic.onPlay()
        assertEquals(listOf(MUSIC_NEXT_ID), toMusic.fetched)

        val toVlog = PrefetchController(video(MUSIC_ID), video(VLOG_ID), 590_000, 1.0f)
        toVlog.onPlay()
        assertTrue(toVlog.fetched.isEmpty())

        // Its category isn't known: not music, as at the end
        val toUnknown = PrefetchController(video(MUSIC_ID), video("prefetchUnknown"), 590_000, 1.0f)
        toUnknown.onPlay()
        assertTrue(toUnknown.fetched.isEmpty())
    }

    /**
     * The mode of the music videos that doesn't go on to another video applies whatever comes next (here Repeat one), and a video
     * that isn't music has the mode of the others (here Play all) whatever comes next
     */
    @Test
    fun aMusicVideoInARepeatModeFetchesNothing() {
        enableMusicAutoplay(PlayerConstants.PLAYBACK_MODE_ALL, PlayerConstants.PLAYBACK_MODE_ONE)

        val toMusic = PrefetchController(video(MUSIC_ID), video(MUSIC_NEXT_ID), 590_000, 1.0f)
        toMusic.onPlay()
        assertTrue(toMusic.fetched.isEmpty())

        val toVlog = PrefetchController(video(MUSIC_ID), video(VLOG_ID), 590_000, 1.0f)
        toVlog.onPlay()
        assertTrue(toVlog.fetched.isEmpty())

        val vlog = PrefetchController(video(VLOG_ID), video(MUSIC_NEXT_ID), 590_000, 1.0f)
        vlog.onPlay()
        assertEquals(listOf(MUSIC_NEXT_ID), vlog.fetched)
    }

    /**
     * One at a time: a next video that changed meanwhile (e.g. one added to the queue) is fetched when the one running is done
     */
    @Test
    fun oneAtATimeAndTheLatestNextVideoWins() {
        val controller = PrefetchController(video("current"), video("next"), 590_000, 1.0f)
        val running = TestSubject<Unit>()
        controller.fetch = running

        controller.onPlay()
        assertEquals(listOf("next"), controller.fetched)

        controller.next = video("queued")
        controller.fetch = TestFlows.empty()
        controller.onSeekEnd()
        assertEquals(listOf("next"), controller.fetched)

        running.onComplete()
        assertEquals(listOf("next", "queued"), controller.fetched)
    }

    /**
     * One that failed isn't fetched again while the video plays: its start fetches it, as without the prefetch
     */
    @Test
    fun aFailedOneIsntFetchedAgain() {
        val controller = PrefetchController(video("current"), video("next"), 590_000, 1.0f)
        controller.fetch = TestFlows.error(IllegalStateException("no client had it"))

        controller.onPlay()
        controller.onSeekEnd()
        controller.onPlay()

        assertEquals(listOf("next"), controller.fetched)
    }

    /**
     * The next video's, fetched ahead, are held for its autoplay: a focused card's fetch ahead doesn't replace them, the cache keeps one
     * video's (see VideoLoaderController#prefetchFocused). Once the player is released, the cards' fetches go on.
     */
    @Test
    fun theNextVideosFetchedAheadAreHeldTillThePlayerIsReleased() {
        val controller = PrefetchController(video("current"), video("next"), 590_000, 1.0f)

        controller.onPlay()
        assertEquals("next", getHeldNextVideoIdField().get(null))

        controller.onEngineReleased()
        assertNull(getHeldNextVideoIdField().get(null))
    }

    /**
     * The video whose formats the cards' fetches ahead leave alone (see VideoLoaderController#startFocusPrefetch)
     */
    private fun getHeldNextVideoIdField(): Field {
        val field = VideoLoaderController::class.java.getDeclaredField("heldNextPrefetchVideoId")
        field.isAccessible = true
        return field
    }

    private fun enableMusicAutoplay(otherMode: Int, musicMode: Int) {
        MediaServiceData.instance.dataApiKey = "key"
        PlayerDataEntryPoint.from(contextValue).playbackMode = otherMode
        MusicAutoplayDataEntryPoint.from(contextValue).isEnabled = true
        MusicAutoplayDataEntryPoint.from(contextValue).musicPlaybackMode = musicMode
    }

    private fun idle(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun setCategory(videoId: String, category: String) {
        val method: Method = VideoCategoryManager::class.java.getDeclaredMethod(
            "setCategoryForTesting",
            String::class.java,
            String::class.java
        )
        method.isAccessible = true
        method.invoke(VideoCategoryEntryPoint.from(contextValue), videoId, category)
    }

    private val contextValue: Context get() = RuntimeEnvironment.getApplication()

    private fun video(videoId: String?): Video = Video().apply { this.videoId = videoId }

    /**
     * Playing a 10:00 video, its position going on with the clock at its speed. Its fetches are recorded, not done.
     */
    private class PrefetchController(
        private val video: Video,
        var next: Video?,
        var positionMs: Long,
        private val speed: Float
    ) : VideoLoaderController() {
        val fetched: MutableList<String> = ArrayList()
        private var positionTimeMs = SystemClock.uptimeMillis()
        var isPlaying = true
        var isAllowed = true
        var fetch: Flow<Unit> = TestFlows.empty()
        private val player: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf(PlaybackView::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "isPlaying" -> isPlaying

                "getDurationMsValue" -> DURATION_MS

                "getPositionMsValue" -> positionNow()

                "getSpeedValue" -> speed

                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Long::class.javaPrimitiveType -> 0L
                    Int::class.javaPrimitiveType -> 0
                    Float::class.javaPrimitiveType -> 0f
                    else -> null
                }
            }
        } as PlaybackView

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
            applySuggestions(object : SuggestionsController(hiddenVideoResolver()) {
                override val nextValue: Video? get() = next

                override val previousValue: Video? get() = null
            })
        }

        /**
         * From where it is now: a paused one stays there
         */
        fun setPlaybackRunning(playing: Boolean) {
            positionNow()
            isPlaying = playing
        }

        fun positionNow(): Long {
            val now = SystemClock.uptimeMillis()

            if (isPlaying) {
                positionMs = minOf(DURATION_MS, positionMs + ((now - positionTimeMs) * speed).toLong())
            }

            positionTimeMs = now

            return positionMs
        }

        private fun applySuggestions(suggestions: SuggestionsController) {
            try {
                val field = VideoLoaderController::class.java.getDeclaredField("suggestionsController")
                field.isAccessible = true
                field.set(this, suggestions)
            } catch (e: ReflectiveOperationException) {
                throw IllegalStateException(e)
            }
        }

        override val videoProp: Video? get() = video

        override val playerProp: PlaybackView? get() = player

        override fun isPrefetchAllowed(): Boolean = isAllowed

        override fun getPrefetchObserve(videoId: String): Flow<Unit> {
            fetched.add(videoId)
            return fetch
        }
    }
}

/**
 * The resolver the controllers under test get, with this test application's services.
 */
private fun hiddenVideoResolver(): HiddenVideoResolver = HiddenVideoResolver(
    RuntimeEnvironment.getApplication(),
    StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
    ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
    MembershipManager(
        RuntimeEnvironment.getApplication(),
        { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
    ),
    CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
    { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) },
    { ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
)
