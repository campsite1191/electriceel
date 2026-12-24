package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Hide watched from Home or Subscriptions (see MediaServiceData.CONTENT_WATCHED_*) also hides the videos watched in the app.
 * YouTube's progress is filtered in MediaServiceCore (see MediaGroupOptions), but YouTube may still have a video played to the
 * end in the app as barely watched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupHideWatchedTest {
    private lateinit var mediaServiceData: MediaServiceData
    private lateinit var stateService: VideoStateService
    private val playedIds = ArrayList<String>()
    private var videoCount = 0

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        GlobalPreferencesEntryPoint.from(context)
        mediaServiceData = MediaServiceData.instance()
        stateService = VideoStateServiceEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        // As in the other tests: MediaServiceData doesn't read its saved values in them
        mediaServiceData.setHiddenContentInSettings(0)

        for (videoId in playedIds) {
            stateService.removeByVideoId(videoId)
        }

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun videoWatchedInTheAppIsShownByDefault() {
        assertEquals(1, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).getSize())
        assertEquals(1, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).getSize())
    }

    /**
     * YouTube's card says barely watched, or nothing (e.g. incognito, or history paused): the app played it to the end
     */
    @Test
    fun videoWatchedInTheAppIsHiddenFromHome() {
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true)

        val barelyOnCard = createWatchedInApp()
        barelyOnCard.percentWatched = 5f
        val started = createVideo(-1f)
        savePlayed(started, DURATION_MS / 2)

        val home = createSection(MediaGroup.TYPE_HOME, barelyOnCard, createWatchedInApp(), started, createVideo(-1f))

        assertEquals(2, home.getSize())
        assertEquals(started.videoId, home.get(0)!!.videoId)
    }

    @Test
    fun eachSectionGoesByItsOwnOption() {
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true)

        assertEquals(0, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).getSize())
        assertEquals(1, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).getSize())

        mediaServiceData.setHiddenContentInSettings(0)
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true)

        assertEquals(1, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).getSize())
        assertEquals(0, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).getSize())
    }

    /**
     * As MediaServiceCore filters it: by the feed, Subscriptions
     */
    @Test
    fun subscriptionsRowOfHomeGoesBySubscriptions() {
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true)

        val subscriptionsRow = VideoGroup.from(
            TestMediaGroup(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()),
            HOME,
            0,
            null,
            Row.subscriptions()
        )

        assertEquals(0, subscriptionsRow.getSize())
    }

    @Test
    fun otherSectionsAreLeftAlone() {
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true)
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true)

        val sections = intArrayOf(
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_WATCH_LATER,
            MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_CHANNEL,
            MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_SUGGESTIONS
        )

        for (sectionId in sections) {
            assertEquals("section $sectionId", 1, createSection(sectionId, createWatchedInApp()).getSize())
        }
    }

    /**
     * A live stream, a chapter, and a card without a video (e.g. a channel or a playlist) are left alone
     */
    @Test
    fun onlyVideosAreHidden() {
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true)

        val live = createWatchedInApp()
        live.isLive = true
        val chapter = createWatchedInApp()
        chapter.isChapter = true
        val playlist = Video()
        playlist.itemType = MediaItem.TYPE_PLAYLIST
        playlist.playlistId = "PLclimbing"
        playlist.title = "Climbing"

        assertEquals(3, createSection(MediaGroup.TYPE_HOME, live, chapter, playlist).getSize())
    }

    /**
     * A row left with only cards without a video isn't shown (see BrowsePresenter)
     */
    @Test
    fun hiddenWatchedVideosAreCounted() {
        mediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true)

        val channel = Video()
        channel.itemType = MediaItem.TYPE_CHANNEL
        channel.channelId = "UCclimbing"
        channel.title = "Climbing"

        val home = createSection(MediaGroup.TYPE_HOME, createWatchedInApp(), channel)

        assertEquals(1, home.getSize())
        assertTrue(home.hasOnlyHiddenVideos())
    }

    /**
     * Played to 90% in the app, nothing on YouTube's card
     */
    private fun createWatchedInApp(): Video {
        val video = createVideo(-1f)
        savePlayed(video, DURATION_MS * 9 / 10)
        return video
    }

    private fun savePlayed(video: Video, positionMs: Long) {
        stateService.save(State(video, positionMs, DURATION_MS))
        playedIds.add(video.videoId!!)
    }

    private fun createVideo(percentWatched: Float): Video {
        videoCount++
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "watchedVideo$videoCount"
        video.title = "Video $videoCount"
        video.percentWatched = percentWatched
        return video
    }

    private companion object {
        private val HOME = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)
        private const val DURATION_MS = 600_000L

        private fun createSection(sectionId: Int, vararg videos: Video): VideoGroup {
            val group = VideoGroup.from(BrowseSection(sectionId, "Section", BrowseSection.TYPE_GRID, 0))

            for (video in videos) {
                group.add(video)
            }

            return group
        }
    }

    private class TestMediaGroup(type: Int, vararg videos: Video) : MediaGroup {
        private val mType = type
        private val items = ArrayList<MediaItem?>()

        init {
            for (video in videos) {
                items.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int get() = mType

        override val mediaItems: List<MediaItem?> get() = items

        override val title: String? get() = null

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String? get() = null

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = items.isEmpty()

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = false

        override val isSearchTopicRow: Boolean get() = false

        override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int get() = 0
    }
}
