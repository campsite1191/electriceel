package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.config.prefs.KeywordFilterData
import com.campsite1191.cove.config.prefs.OldVideosData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.ShowsData
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.KeywordFilterDataEntryPoint
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import java.util.ArrayList

/**
 * The sidebar sections of the subscription groups: the marks of Hide or mark content, and their watched videos hidden. The rows added
 * to Home go by the sections they come from: the Subscriptions row, the rows of the subscription groups.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupSubscriptionGroupSectionsTest {
    private lateinit var showsData: ShowsData
    private lateinit var channelGroupData: ChannelGroupFilterData
    private lateinit var stateService: VideoStateService
    private val playedIds = ArrayList<String>()
    private var videoCount = 0

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        showsData = ShowsDataEntryPoint.from(context)
        channelGroupData = ChannelGroupFilterDataEntryPoint.from(context)
        stateService = VideoStateServiceEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        // The defaults
        showsData.setMode(SectionFilterData.MODE_SHOW)
        channelGroupData.setWatchedHidden(false)

        for (videoId in playedIds) {
            stateService.removeByVideoId(videoId)
        }

        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    /**
     * Their ids are hashes: they're one section of the settings, and one of AiSList
     */
    @Test
    fun groupSectionsAreOneSectionOfTheFilters() {
        val climbing = createGroupGrid("Climbing")
        val cooking = createGroupGrid("Cooking")

        assertEquals(SectionFilterData.SECTION_CHANNEL_GROUPS, climbing.getFilterSectionId())
        assertEquals(SectionFilterData.SECTION_CHANNEL_GROUPS, cooking.getFilterSectionId())
        assertEquals(AiSListFilterData.SECTION_CHANNEL_GROUPS, climbing.getAiSListSection())

        // Another pinned section isn't one
        val pinnedChannel = VideoGroup.from(BrowseSection("Channel".hashCode(), "Channel", BrowseSection.TYPE_GRID, 0, false, Video()))

        assertEquals("Channel".hashCode(), pinnedChannel.getFilterSectionId())
        assertEquals(-1, pinnedChannel.getAiSListSection())
    }

    /**
     * A row added to Home goes by the section it comes from, for AiSList, the keywords and Hide or mark content: the feed of a group
     * has no type, it's the subscription groups'; the Subscriptions row is Subscriptions'. YouTube's rows are Home's.
     */
    @Test
    fun rowsOfHomeGoByTheirSections() {
        val groupRow = createRow(Row.channelGroup("group", "Climbing"), createVideo(-1f))
        val subscriptionsRow = createSubscriptionsRow(createVideo(-1f))
        val youTubeRow = createYouTubeRow(createVideo(-1f))

        assertEquals(AiSListFilterData.SECTION_CHANNEL_GROUPS, groupRow.getAiSListSection())
        assertEquals(SectionFilterData.SECTION_CHANNEL_GROUPS, groupRow.getFilterSectionId())
        assertEquals(AiSListFilterData.SECTION_SUBSCRIPTIONS, subscriptionsRow.getAiSListSection())
        assertEquals(MediaGroup.TYPE_SUBSCRIPTIONS, subscriptionsRow.getFilterSectionId())
        assertEquals(AiSListFilterData.SECTION_HOME, youTubeRow.getAiSListSection())
        assertEquals(MediaGroup.TYPE_HOME, youTubeRow.getFilterSectionId())
        // Out of Home, a feed without a type is still none of AiSList's
        assertEquals(-1, VideoGroup.getAiSListSection(MediaGroup.TYPE_UNDEFINED, SUBSCRIPTIONS, null))
        assertEquals(-1, VideoGroup.getAiSListSection(MediaGroup.TYPE_UNDEFINED, null, null))
        assertEquals(MediaGroup.TYPE_SUBSCRIPTIONS, VideoGroup.getFilterSectionId(SUBSCRIPTIONS, AiSListFilterData.SECTION_SUBSCRIPTIONS))
    }

    /**
     * Hidden in Subscriptions and marked in the subscription groups, shown in Home: so are the rows of Home of each
     */
    @Test
    fun showIsFilteredInRowsOfHomeAsInTheirSections() {
        showsData.setMode(SectionFilterData.MODE_SHOW)
        showsData.setMode(MediaGroup.TYPE_SUBSCRIPTIONS, SectionFilterData.MODE_HIDE)
        showsData.setMode(SectionFilterData.SECTION_CHANNEL_GROUPS, SectionFilterData.MODE_MARK)

        val subscriptionsRow = createSubscriptionsRow(createShow(), createVideo(-1f))
        val groupRow = createRow(Row.channelGroup("group", "Climbing"), createShow())
        val youTubeRow = createYouTubeRow(createShow())

        assertEquals(1, subscriptionsRow.getSize())
        assertFalse(subscriptionsRow.get(0)!!.isShow)
        assertEquals(1, groupRow.getSize())
        assertTrue(groupRow.get(0)!!.isShowMarked)
        assertEquals(1, youTubeRow.getSize())
        assertFalse(youTubeRow.get(0)!!.isShowMarked)
    }

    /**
     * Old videos: the Subscriptions row of Home goes by Subscriptions, the rows of the groups by the groups (one of the sections),
     * as their sections do
     */
    @Test
    fun oldVideosInRowsOfHomeGoByTheirSections() {
        val oldVideos = OldVideosDataEntryPoint.from(RuntimeEnvironment.getApplication())

        try {
            oldVideos.setPeriodMonths(12)
            oldVideos.setEnabled(true)
            oldVideos.setSectionEnabled(MediaGroup.TYPE_HOME, false)
            oldVideos.setSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS, true)
            oldVideos.setSectionEnabled(SectionFilterData.SECTION_CHANNEL_GROUPS, false)

            assertEquals(0, createSubscriptionsRow(createOldVideo()).getSize())
            assertEquals(1, createYouTubeRow(createOldVideo()).getSize())
            assertEquals(1, createRow(Row.channelGroup("group", "Climbing"), createOldVideo()).getSize())
            assertEquals(1, createGroupGrid("Climbing", createOldVideo()).getSize())

            oldVideos.setSectionEnabled(SectionFilterData.SECTION_CHANNEL_GROUPS, true)

            assertEquals(0, createRow(Row.channelGroup("group", "Climbing"), createOldVideo()).getSize())
            assertEquals(0, createGroupGrid("Climbing", createOldVideo()).getSize())
        } finally {
            // The defaults
            oldVideos.setEnabled(false)
            oldVideos.setSectionEnabled(MediaGroup.TYPE_HOME, true)
            oldVideos.setSectionEnabled(MediaGroup.TYPE_SUBSCRIPTIONS, true)
            oldVideos.setSectionEnabled(SectionFilterData.SECTION_CHANNEL_GROUPS, true)
        }
    }

    /**
     * A subscription group is one of the feeds: as its rows of Home, its section has the keywords hidden
     */
    @Test
    fun keywordsAreHiddenFromGroupSections() {
        val keywords = KeywordFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
        keywords.addKeyword("Rally")

        try {
            val rally = createVideo(-1f)
            rally.title = "Rally day"

            val group = createGroupGrid("Climbing", rally, createVideo(-1f))

            assertEquals(1, group.getSize())
            assertFalse("Rally day" == group.get(0)!!.title)
        } finally {
            keywords.removeKeyword("Rally")
        }
    }

    @Test
    fun keywordsAreHiddenFromGroupRowsOfHome() {
        val keywords = KeywordFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
        keywords.addKeyword("Rally")

        try {
            val rally = createVideo(-1f)
            rally.title = "Rally day"

            val groupRow = createRow(Row.channelGroup("group", "Climbing"), rally, createVideo(-1f))

            assertEquals(1, groupRow.getSize())
            assertFalse("Rally day" == groupRow.get(0)!!.title)
        } finally {
            keywords.removeKeyword("Rally")
        }
    }

    @Test
    fun showIsMarkedInGroupSections() {
        showsData.setMode(SectionFilterData.MODE_MARK)

        val group = createGroupGrid("Climbing")
        group.add(createShow())

        assertTrue(group.get(0)!!.isShowMarked)

        showsData.setMode(SectionFilterData.SECTION_CHANNEL_GROUPS, SectionFilterData.MODE_SHOW)

        val unpicked = createGroupGrid("Climbing")
        unpicked.add(createShow())

        assertFalse(unpicked.get(0)!!.isShowMarked)
    }

    @Test
    fun watchedVideosAreShownByDefault() {
        val group = createGroupGrid("Climbing", createVideo(100f))

        assertEquals(1, group.getSize())
    }

    @Test
    fun watchedVideosAreHiddenFromGroupSections() {
        channelGroupData.setWatchedHidden(true)

        val group = createGroupGrid("Climbing", createVideo(81f), createVideo(80f), createVideo(-1f), createVideo(100f))

        assertEquals(2, group.getSize())
        assertEquals(80f, group.get(0)!!.percentWatched, 0f)
        assertEquals(-1f, group.get(1)!!.percentWatched, 0f)
    }

    @Test
    fun liveStreamIsLeftAlone() {
        channelGroupData.setWatchedHidden(true)

        val live = createVideo(100f)
        live.isLive = true

        assertEquals(1, createGroupGrid("Climbing", live).getSize())
    }

    /**
     * The card doesn't say (e.g. incognito, or history paused): the app played it
     */
    @Test
    fun videoWatchedInTheAppIsHidden() {
        channelGroupData.setWatchedHidden(true)

        val played = createVideo(-1f)
        val started = createVideo(-1f)
        savePlayed(played, DURATION_MS * 9 / 10)
        savePlayed(started, DURATION_MS / 10)

        val group = createGroupGrid("Climbing", played, started)

        assertEquals(1, group.getSize())
        assertEquals(started.videoId, group.get(0)!!.videoId)
    }

    @Test
    fun watchedVideosAreHiddenFromGroupRowsOfHome() {
        channelGroupData.setWatchedHidden(true)

        val groupRow = createRow(Row.channelGroup("group", "Climbing"), createVideo(100f), createVideo(10f))
        val subscriptionsRow = createRow(Row.subscriptions(), createVideo(100f))
        val youTubeRow = createRow(null, createVideo(100f))

        assertEquals(1, groupRow.getSize())
        assertEquals(1, subscriptionsRow.getSize())
        assertEquals(1, youTubeRow.getSize())
    }

    @Test
    fun otherSectionsAreLeftAlone() {
        channelGroupData.setWatchedHidden(true)

        val subscriptions = VideoGroup.from(SUBSCRIPTIONS)
        subscriptions.add(createVideo(100f))

        assertEquals(1, subscriptions.getSize())
    }

    /**
     * A row left with only cards without a video isn't shown (see BrowsePresenter)
     */
    @Test
    fun hiddenWatchedVideosAreCounted() {
        channelGroupData.setWatchedHidden(true)

        val channel = Video()
        channel.itemType = MediaItem.TYPE_CHANNEL
        channel.channelId = "UCclimbing"
        channel.title = "Climbing"

        val row = createRow(Row.channelGroup("group", "Climbing"), createVideo(100f), createVideo(100f), channel)

        assertEquals(1, row.getSize())
        assertTrue(row.hasOnlyHiddenVideos())
    }

    private fun createOldVideo(): Video {
        val video = createVideo(-1f)
        video.secondTitle = "Some Channel • 1.2M views • 2 years ago"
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
        video.videoId = "groupVideo$videoCount"
        video.title = "Video $videoCount"
        video.percentWatched = percentWatched
        return video
    }

    private fun createShow(): Video {
        videoCount++
        val video = Video()
        video.itemType = MediaItem.TYPE_PLAYLIST
        video.isShow = true
        video.channelId = "VLPLshow$videoCount"
        video.title = "Show $videoCount"
        return video
    }

    private companion object {
        private val HOME = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)
        private val SUBSCRIPTIONS = BrowseSection(MediaGroup.TYPE_SUBSCRIPTIONS, "Subscriptions", BrowseSection.TYPE_GRID, 0)
        private const val DURATION_MS = 600_000L

        private fun createGroupGrid(title: String, vararg videos: Video): VideoGroup {
            val pinned = Video()
            pinned.channelGroupId = title
            val group = VideoGroup.from(BrowseSection(title.hashCode(), title, BrowseSection.TYPE_GRID, 0, false, pinned))

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        private fun createRow(addedHomeRow: Row?, vararg videos: Video): VideoGroup =
            VideoGroup.from(TestMediaGroup(MediaGroup.TYPE_UNDEFINED, *videos), HOME, 0, null, addedHomeRow)

        /**
         * The Subscriptions row added to Home: the feed of Subscriptions, of its type
         */
        private fun createSubscriptionsRow(vararg videos: Video): VideoGroup =
            VideoGroup.from(TestMediaGroup(MediaGroup.TYPE_SUBSCRIPTIONS, *videos), HOME, 0, null, Row.subscriptions())

        /**
         * A row of YouTube's Home
         */
        private fun createYouTubeRow(vararg videos: Video): VideoGroup =
            VideoGroup.from(TestMediaGroup(MediaGroup.TYPE_HOME, *videos), HOME, 0, null, null)
    }

    /**
     * A feed, as the one of a subscription group (see ChannelFeedService of MediaServiceCore), which has no type
     */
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
