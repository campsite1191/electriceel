package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.StreamedData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.FileHelpers
import kotlinx.coroutines.flow.Flow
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
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.lang.reflect.Proxy

/**
 * The live streams that ended among the History cards, which come without the date (see StreamedManager)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class StreamedManagerTest {
    private val mContext: Context = RuntimeEnvironment.getApplication()
    private val mLookups = ArrayList<List<String>>()
    private val mStreams = HashMap<String, Boolean>()
    private lateinit var mData: StreamedData
    private var mCollaborationsMode = 0
    private var mWatchLaterMode = 0
    private var mShortsDateEnabled = false
    private lateinit var mManager: StreamedManager

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        mData = StreamedDataEntryPoint.from(mContext)
        mData.setMode(SectionFilterData.MODE_MARK)
        disableOtherLookups()
        mManager = StreamedManagerEntryPoint.from(mContext)
        mManager.resetForTesting { videoIds -> lookup(videoIds!!) }
        deleteVideosFile()
        mStreams["stream"] = true
        mStreams["video"] = false
    }

    @After
    fun tearDown() {
        // The defaults
        mData.setMode(SectionFilterData.MODE_MARK)
        CollaborationsDataEntryPoint.from(mContext).setMode(mCollaborationsMode)
        WatchLaterDataEntryPoint.from(mContext).setMode(mWatchLaterMode)
        MainUIDataEntryPoint.from(mContext).setShortsDateEnabled(mShortsDateEnabled)
        deleteVideosFile()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun historyStreamNeverAppearsUnmarked() {
        val lookup = TestSubject<Map<String, Boolean>>() // ends when the test says
        mManager.resetForTesting { lookup }
        val history = createSection(MediaGroup.TYPE_HISTORY)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            HiddenVideoResolver(
                mContext,
                mManager,
                ShortsDateManagerEntryPoint.from(mContext),
                MembershipManager(mContext, dagger.Lazy { MembersDataEntryPoint.from(mContext) }),
                CollaborationManagerEntryPoint.from(mContext),
                dagger.Lazy { MembersDataEntryPoint.from(mContext) },
                { ChannelGroupFilterDataEntryPoint.from(mContext) }
            ).resolveGroup(TestFlows.just(createGrid(createVideo("stream"), createVideo("video"))), history),
            { shown.add(it) }
        )

        // Held while it's looked up
        assertTrue(shown.isEmpty())

        lookup.onNext(mStreams)
        lookup.onComplete()

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown[0], history)
        assertEquals(2, group.getSize())
        assertTrue(group.get(0)!!.isStreamedMarked)
        assertFalse(group.get(1)!!.isStreamedMarked)
    }

    /**
     * Nothing is hidden from History: it's marked there instead
     */
    @Test
    fun historyStreamIsMarkedInHideMode() {
        mData.setMode(SectionFilterData.MODE_HIDE)
        val grid = createGrid(createVideo("stream"))

        resolve(grid, MediaGroup.TYPE_HISTORY)
        val group = VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY))

        assertEquals(1, group.getSize())
        assertTrue(group.get(0)!!.isStreamedMarked)
    }

    /**
     * The other sections have the date on the cards
     */
    @Test
    fun onlyHistoryIsLookedUp() {
        resolve(createGrid(createVideo("stream")), MediaGroup.TYPE_SUBSCRIPTIONS)
        resolve(createGrid(createVideo("stream")), MediaGroup.TYPE_HOME)

        assertTrue(mLookups.isEmpty())
    }

    @Test
    fun nothingIsLookedUpWhileTheSettingIsOffInHistory() {
        mData.setMode(MediaGroup.TYPE_HISTORY, SectionFilterData.MODE_SHOW)
        val grid = createGrid(createVideo("stream"))
        resolve(grid, MediaGroup.TYPE_HISTORY)

        mData.setMode(SectionFilterData.MODE_SHOW)
        resolve(grid, MediaGroup.TYPE_HISTORY)

        assertTrue(mLookups.isEmpty())
        assertFalse(VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY)).get(0)!!.isStreamedMarked)
    }

    /**
     * A live or upcoming one isn't marked (see VideoGroup), a short is never one
     */
    @Test
    fun onlyVideosThatCanBeStreamsAreLookedUp() {
        val live = createCard("live")
        live.isLive = true
        val upcoming = createCard("upcoming")
        upcoming.isUpcoming = true

        resolve(
            createGrid(createVideo("stream"), SimpleMediaItem.from(live), SimpleMediaItem.from(upcoming), createShort("short")),
            MediaGroup.TYPE_HISTORY
        )

        assertEquals(listOf(listOf("stream")), mLookups)
    }

    @Test
    fun videoIsLookedUpOnce() {
        resolve(createGrid(createVideo("stream"), createVideo("video")), MediaGroup.TYPE_HISTORY)
        resolve(createGrid(createVideo("stream"), createVideo("video"), createVideo("new")), MediaGroup.TYPE_HISTORY)

        assertEquals(listOf(listOf("stream", "video"), listOf("new")), mLookups)
    }

    /**
     * Not known while it's live or to come: it's tried again with the next cards
     */
    @Test
    fun videoLeftOutIsTriedAgain() {
        resolve(createGrid(createVideo("stream"), createVideo("unknown")), MediaGroup.TYPE_HISTORY)
        resolve(createGrid(createVideo("stream"), createVideo("unknown")), MediaGroup.TYPE_HISTORY)

        assertEquals(listOf(listOf("stream", "unknown"), listOf("unknown")), mLookups)
    }

    @Test
    fun failedLookupShowsTheCardsAndIsTriedAgain() {
        mManager.resetForTesting { videoIds ->
            mLookups.add(videoIds!!)
            TestFlows.error(IllegalStateException("No network"))
        }
        val grid = createGrid(createVideo("stream"))

        val shown = resolve(grid, MediaGroup.TYPE_HISTORY)
        resolve(grid, MediaGroup.TYPE_HISTORY)

        assertEquals(1, shown.size)
        assertFalse(VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY)).get(0)!!.isStreamedMarked)
        assertEquals(2, mLookups.size)
    }

    @Test
    fun videosAreKeptOnDisk() {
        resolve(createGrid(createVideo("stream"), createVideo("video")), MediaGroup.TYPE_HISTORY)

        mManager.saveVideosForTesting()
        mManager.restoreVideosForTesting()
        ShadowLooper.shadowMainLooper().idle()
        mLookups.clear()

        val grid = createGrid(createVideo("stream"), createVideo("video"))
        resolve(grid, MediaGroup.TYPE_HISTORY)
        val group = VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY))

        assertTrue(mLookups.isEmpty())
        assertTrue(group.get(0)!!.isStreamedMarked)
        assertFalse(group.get(1)!!.isStreamedMarked)
    }

    @Test
    fun brokenLinesOnDiskAreSkipped() {
        FileHelpers.stringToFile("stream\t1\nbroken\n\t1\nempty\t\nother\t2\n", mManager.getVideosFileForTesting())

        mManager.restoreVideosForTesting()
        ShadowLooper.shadowMainLooper().idle()
        resolve(createGrid(createVideo("stream"), createVideo("broken"), createVideo("empty"), createVideo("other")), MediaGroup.TYPE_HISTORY)

        assertEquals(listOf(listOf("broken", "empty", "other")), mLookups)
    }

    private fun lookup(videoIds: List<String>): Flow<Map<String, Boolean>> {
        mLookups.add(videoIds)
        val result = HashMap<String, Boolean>()

        for (videoId in videoIds) {
            mStreams[videoId]?.let { result[videoId] = it }
        }

        return TestFlows.just(result)
    }

    private fun resolve(grid: MediaGroup, sectionType: Int): List<MediaGroup> {
        val shown = ArrayList<MediaGroup>()
        TestFlows.subscribe(
            HiddenVideoResolver(
                mContext,
                mManager,
                ShortsDateManagerEntryPoint.from(mContext),
                MembershipManager(mContext, dagger.Lazy { MembersDataEntryPoint.from(mContext) }),
                CollaborationManagerEntryPoint.from(mContext),
                dagger.Lazy { MembersDataEntryPoint.from(mContext) },
                { ChannelGroupFilterDataEntryPoint.from(mContext) }
            ).resolveGroup(TestFlows.just(grid), createSection(sectionType)),
            { shown.add(it) }
        )
        return shown
    }

    /**
     * Nothing else holds the cards (see HiddenVideoResolver)
     */
    private fun disableOtherLookups() {
        val collaborationsData = CollaborationsDataEntryPoint.from(mContext)
        mCollaborationsMode = collaborationsData.getMode()
        collaborationsData.setMode(SectionFilterData.MODE_SHOW)
        val watchLaterData = WatchLaterDataEntryPoint.from(mContext)
        mWatchLaterMode = watchLaterData.getMode()
        watchLaterData.setMode(SectionFilterData.MODE_SHOW)
        val mainUIData: MainUIData = MainUIDataEntryPoint.from(mContext)
        mShortsDateEnabled = mainUIData.isShortsDateEnabled()
        mainUIData.setShortsDateEnabled(false)
        val aiSListData = AiSListFilterDataEntryPoint.from(mContext)

        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            aiSListData.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                aiSListData.setHideEnabled(list, section, false)
            }
        }
    }

    private fun deleteVideosFile() {
        val file: File = mManager.getVideosFileForTesting()

        if (file.exists()) {
            file.delete()
        }
    }

    private fun createSection(type: Int): BrowseSection =
        BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0)

    private fun createGrid(vararg items: MediaItem): MediaGroup = TestMediaGroup(items.toList())

    private fun createVideo(videoId: String): MediaItem = SimpleMediaItem.from(createCard(videoId))

    /**
     * Only what the cards read, the rest is empty
     */
    private fun createShort(videoId: String): MediaItem {
        val values = HashMap<String, Any>()
        values["getVideoId"] = videoId
        values["getTitle"] = "Short $videoId"
        values["getSecondTitle"] = HISTORY_INFO
        values["isShorts"] = true

        return Proxy.newProxyInstance(
            MediaItem::class.java.classLoader,
            arrayOf<Class<*>>(MediaItem::class.java)
        ) { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args!![0]
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "Short $videoId"
                else -> if (values.containsKey(method.name)) {
                    values[method.name]
                } else {
                    when (method.returnType) {
                        Boolean::class.javaPrimitiveType -> false
                        Int::class.javaPrimitiveType -> -1
                        Long::class.javaPrimitiveType -> -1L
                        Double::class.javaPrimitiveType -> 0.0
                        else -> null
                    }
                }
            }
        } as MediaItem
    }

    private fun createCard(videoId: String): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.secondTitle = HISTORY_INFO
        return video
    }

    private class TestMediaGroup(private val mItems: List<MediaItem?>) : MediaGroup {
        override val type: Int
            get() = MediaGroup.TYPE_HISTORY

        override val mediaItems: List<MediaItem?>
            get() = mItems

        override val title: String?
            get() = "History"

        override val channelId: String?
            get() = null

        override val params: String?
            get() = null

        override val reloadPageKey: String?
            get() = null

        override val nextPageKey: String?
            get() = null

        override val channelUrl: String?
            get() = null

        override fun isEmpty(): Boolean = mItems.isEmpty()

        override val topic: Int
            get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean
            get() = false

        override val isSearchTopicRow: Boolean
            get() = false

        override val rowKind: Int
            get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int
            get() = 0
    }

    companion object {
        private const val HISTORY_INFO = "World Climbing • 161K views" // TV History gives no date
    }
}
