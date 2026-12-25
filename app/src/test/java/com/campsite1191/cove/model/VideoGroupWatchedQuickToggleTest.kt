package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.OpenedVideosData
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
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
 * The watched quick toggle (see QuickTogglePresenter.TOGGLE_WATCHED): off, the watched options don't apply. Subscriptions goes by
 * MediaServiceData.isContentHidden, the subscription groups and the opened videos are the app's own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupWatchedQuickToggleTest {
    private lateinit var mMediaServiceData: MediaServiceData
    private lateinit var mChannelGroupData: ChannelGroupFilterData
    private lateinit var mOpenedVideosData: OpenedVideosData
    private lateinit var mStateService: VideoStateService
    private val mPlayedIds = ArrayList<String>()
    private var mVideoCount = 0

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        mMediaServiceData = MediaServiceData.instance
        mChannelGroupData = ChannelGroupFilterDataEntryPoint.from(context)
        mOpenedVideosData = OpenedVideosDataEntryPoint.from(context)
        mStateService = VideoStateServiceEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        // The defaults. As in the other tests: MediaServiceData doesn't read its saved values in them.
        mMediaServiceData.updateHiddenContentInSettings(0)
        mMediaServiceData.updateWatchedQuickToggleEnabled(false)
        mMediaServiceData.updateWatchedQuickToggleHiding(false)
        mChannelGroupData.applyWatchedHidden(false)
        mOpenedVideosData.isHidden = false

        for (videoId in mPlayedIds) {
            mStateService.removeByVideoId(videoId)
        }

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * The toggle not enabled: its state, off by default, changes nothing
     */
    @Test
    fun watchedOptionsApplyWithoutTheQuickToggle() {
        hideWatchedEverywhere()

        assertWatchedHidden()
    }

    @Test
    fun quickToggleOnHidesAsTheOptionsAreSet() {
        hideWatchedEverywhere()
        mMediaServiceData.updateWatchedQuickToggleEnabled(true)
        mMediaServiceData.updateWatchedQuickToggleHiding(true)

        assertWatchedHidden()
    }

    @Test
    fun quickToggleOffShowsTheWatchedVideos() {
        hideWatchedEverywhere()
        mMediaServiceData.updateWatchedQuickToggleEnabled(true)
        mMediaServiceData.updateWatchedQuickToggleHiding(false)

        assertEquals(1, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).size)
        assertEquals(1, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).size)
        assertEquals(1, createGroupGrid("Climbing", createVideo(100f)).size)
        assertEquals(1, createSection(MediaGroup.TYPE_NOTIFICATIONS, createVideo(50f)).size)
    }

    /**
     * Back on, the options apply again, as they're set
     */
    @Test
    fun quickToggleBackOnHidesAgain() {
        hideWatchedEverywhere()
        mMediaServiceData.updateWatchedQuickToggleEnabled(true)
        mMediaServiceData.updateWatchedQuickToggleHiding(false)
        mMediaServiceData.updateWatchedQuickToggleHiding(true)

        assertWatchedHidden()
    }

    private fun hideWatchedEverywhere() {
        mMediaServiceData.updateContentHidden(MediaServiceData.CONTENT_WATCHED_ALL, true)
        mChannelGroupData.applyWatchedHidden(true)
        mOpenedVideosData.isHidden = true
    }

    private fun assertWatchedHidden() {
        // Home's watched videos are opened ones: only the opened videos option hides them there
        assertEquals(0, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).size)
        assertEquals(0, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).size)
        assertEquals(0, createGroupGrid("Climbing", createVideo(100f)).size)
        // Only the opened videos hide videos from Notifications in VideoGroup
        assertEquals(0, createSection(MediaGroup.TYPE_NOTIFICATIONS, createVideo(50f)).size)
    }

    private fun createSection(sectionId: Int, vararg videos: Video): VideoGroup {
        val group = VideoGroup.from(BrowseSection(sectionId, "Section", BrowseSection.TYPE_GRID, 0))

        for (video in videos) {
            group.add(video)
        }

        return group
    }

    private fun createGroupGrid(title: String, vararg videos: Video): VideoGroup {
        val pinned = Video()
        pinned.channelGroupId = title
        val group = VideoGroup.from(BrowseSection(title.hashCode(), title, BrowseSection.TYPE_GRID, 0, false, pinned))

        for (video in videos) {
            group.add(video)
        }

        return group
    }

    /**
     * Played to 90% in the app, nothing on YouTube's card
     */
    private fun createWatchedInApp(): Video {
        val video = createVideo(-1f)
        mStateService.save(State(video, DURATION_MS * 9 / 10, DURATION_MS))
        mPlayedIds.add(video.videoId!!)
        return video
    }

    private fun createVideo(percentWatched: Float): Video {
        mVideoCount++
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "toggleVideo$mVideoCount"
        video.title = "Video $mVideoCount"
        video.percentWatched = percentWatched
        return video
    }

    private companion object {
        private const val DURATION_MS = 600_000L
    }
}
