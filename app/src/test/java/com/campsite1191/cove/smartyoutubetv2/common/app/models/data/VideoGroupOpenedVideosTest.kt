package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.OpenedVideosData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Hide videos you've opened (see OpenedVideosData): every video with progress on it, in the feeds. Not search or channels.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupOpenedVideosTest {
    private lateinit var data: OpenedVideosData
    private lateinit var stateService: VideoStateService
    private val playedIds = ArrayList<String?>()
    private var videoCount = 0

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = OpenedVideosDataEntryPoint.from(context)
        stateService = VideoStateServiceEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        // The default
        data.isHidden = false

        for (videoId in playedIds) {
            stateService.removeByVideoId(videoId)
        }

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun openedVideosAreShownByDefault() {
        assertEquals(2, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createVideo(50f), createVideo(1f)).getSize())
    }

    /**
     * However little: a video only just opened too. One without progress (0, or none on the card) stays.
     */
    @Test
    fun anyProgressHidesTheVideo() {
        data.isHidden = true

        val subscriptions = createSection(
            MediaGroup.TYPE_SUBSCRIPTIONS,
            createVideo(1f),
            createVideo(50f),
            createVideo(100f),
            createVideo(0f),
            createVideo(-1f)
        )

        assertEquals(2, subscriptions.getSize())
        assertEquals(0f, subscriptions.get(0)!!.percentWatched, 0f)
        assertEquals(-1f, subscriptions.get(1)!!.percentWatched, 0f)
    }

    /**
     * The card doesn't say (e.g. incognito, or history paused): the app played it. One the app left at the start stays.
     */
    @Test
    fun videoOpenedInTheAppIsHidden() {
        data.isHidden = true

        val played = createVideo(-1f)
        val atStart = createVideo(-1f)
        savePlayed(played, 5_000L)
        savePlayed(atStart, 0L)

        val subscriptions = createSection(MediaGroup.TYPE_SUBSCRIPTIONS, played, atStart)

        assertEquals(1, subscriptions.getSize())
        assertEquals(atStart.videoId, subscriptions.get(0)!!.videoId)
    }

    @Test
    fun liveStreamIsLeftAlone() {
        data.isHidden = true

        val live = createVideo(50f)
        live.isLive = true

        assertEquals(1, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, live).getSize())
    }

    @Test
    fun openedVideosAreHiddenFromTheFeeds() {
        data.isHidden = true

        val feeds = intArrayOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_SHORTS,
            MediaGroup.TYPE_NOTIFICATIONS
        )

        for (sectionId in feeds) {
            assertEquals("section $sectionId", 0, createSection(sectionId, createVideo(50f)).getSize())
        }

        val pinned = Video()
        pinned.channelGroupId = "Climbing"
        val group = VideoGroup.from(BrowseSection("Climbing".hashCode(), "Climbing", BrowseSection.TYPE_GRID, 0, false, pinned))
        group.add(createVideo(50f))

        assertEquals(0, group.getSize())
    }

    /**
     * The lists the user keeps, and the player's suggestions
     */
    @Test
    fun listsAreLeftAlone() {
        data.isHidden = true

        val lists = intArrayOf(
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_WATCH_LATER,
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_MY_VIDEOS
        )

        for (sectionId in lists) {
            assertEquals("section $sectionId", 1, createSection(sectionId, createVideo(50f)).getSize())
        }

        assertEquals(1, createPage(MediaGroup.TYPE_SUGGESTIONS, createVideo(50f)).getSize())
    }

    /**
     * Search, the Channels section and the channel pages, as YouTube's card has it or as the app played it
     */
    @Test
    fun searchAndChannelsAreLeftAlone() {
        data.isHidden = true

        assertEquals(2, createPage(MediaGroup.TYPE_SEARCH, createVideo(50f), createPlayed()).getSize())
        assertEquals(2, createSection(MediaGroup.TYPE_CHANNEL_UPLOADS, createVideo(50f), createPlayed()).getSize())
        assertEquals(2, createPage(MediaGroup.TYPE_CHANNEL_UPLOADS, createVideo(50f), createPlayed()).getSize())
        assertEquals(2, createPage(MediaGroup.TYPE_CHANNEL, createVideo(50f), createPlayed()).getSize())
    }

    private fun savePlayed(video: Video, positionMs: Long) {
        stateService.save(State(video, positionMs, DURATION_MS))
        playedIds.add(video.videoId)
    }

    /**
     * Played in the app, the card doesn't say
     */
    private fun createPlayed(): Video {
        val video = createVideo(-1f)
        savePlayed(video, 5_000L)
        return video
    }

    private fun createVideo(percentWatched: Float): Video {
        videoCount++
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "openedVideo$videoCount"
        video.title = "Video $videoCount"
        video.percentWatched = percentWatched
        return video
    }

    private companion object {
        private const val DURATION_MS = 600_000L

        private fun createSection(sectionId: Int, vararg videos: Video): VideoGroup {
            val group = VideoGroup.from(BrowseSection(sectionId, "Section", BrowseSection.TYPE_GRID, 0))

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        /**
         * Search, a channel page or the player's suggestions: no sidebar section
         */
        private fun createPage(type: Int, vararg videos: Video): VideoGroup {
            val group = VideoGroup.from(ArrayList<Video>())
            group.setType(type)

            for (video in videos) {
                group.add(video)
            }

            return group
        }
    }
}
