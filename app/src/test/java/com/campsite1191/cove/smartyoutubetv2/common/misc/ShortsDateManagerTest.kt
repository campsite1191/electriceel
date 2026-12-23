package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.OldVideosData
import com.campsite1191.cove.config.prefs.SectionFilterData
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
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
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
import java.io.File
import java.lang.reflect.Proxy
import java.util.Collections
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ShortsDateManagerTest {
    private val mContext: Context = RuntimeEnvironment.getApplication()
    private val mLookups = ArrayList<List<String>>()
    private val mDates = HashMap<String, Long>()
    private lateinit var mMainUIData: MainUIData
    private lateinit var mOldVideosData: OldVideosData
    private lateinit var mManager: ShortsDateManager

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(mContext)
        mMainUIData = MainUIDataEntryPoint.from(mContext)
        mMainUIData.setShortsDateEnabled(true)
        mOldVideosData = OldVideosDataEntryPoint.from(mContext)
        mOldVideosData.setEnabled(false)
        mManager = ShortsDateManagerEntryPoint.from(mContext)
        mManager.resetForTesting { videoIds -> lookup(videoIds!!) }
        deleteDatesFile()
    }

    @After
    fun tearDown() {
        mMainUIData.setShortsDateEnabled(false)
        mOldVideosData.setEnabled(false)
        deleteDatesFile()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun ageIsShownLikeOnTheOtherCards() {
        assertEquals("30 seconds ago", getDateText(30L * 1_000))
        assertEquals("1 minute ago", getDateText(60L * 1_000))
        assertEquals("59 minutes ago", getDateText(HOUR_MS - 1))
        assertEquals("1 hour ago", getDateText(HOUR_MS))
        assertEquals("23 hours ago", getDateText(DAY_MS - 1))
        assertEquals("1 day ago", getDateText(DAY_MS))
        assertEquals("6 days ago", getDateText(7 * DAY_MS - 1))
        assertEquals("1 week ago", getDateText(7 * DAY_MS))
        assertEquals("4 weeks ago", getDateText(30 * DAY_MS - 1))
        assertEquals("1 month ago", getDateText(30 * DAY_MS))
        assertEquals("12 months ago", getDateText(365 * DAY_MS - 1))
        assertEquals("1 year ago", getDateText(365 * DAY_MS))
        assertEquals("2 years ago", getDateText(800 * DAY_MS))
    }

    /**
     * A date from the future (e.g. a clock behind) is now
     */
    @Test
    fun dateAfterNowIsNow() {
        assertEquals("0 seconds ago", getDateText(-DAY_MS))
    }

    /**
     * Rounded down like YouTube's: Hide old videos reads the age at most as old as it is
     */
    @Test
    fun hideOldVideosReadsTheAge() {
        for (days in 0..1_000) {
            val ageDays = OldVideoFilter.getAgeDays(getDateText(days * DAY_MS))

            assertTrue("Age of $days days: $ageDays", ageDays >= 0 && ageDays <= days)
        }

        assertTrue(OldVideoFilter.isOlderThan(getDateText(30 * DAY_MS), 1))
        assertFalse(OldVideoFilter.isOlderThan(getDateText(30 * DAY_MS - 1), 1))
        assertTrue(OldVideoFilter.isOlderThan(getDateText(365 * DAY_MS), 12))
    }

    @Test
    fun dateGoesBeforeTheHandle() {
        assertEquals("Some Channel • 3 days ago • @somechannel", ShortsDateManager.addDate(SHELF_INFO, "3 days ago").toString())
        assertEquals("3 days ago • @somechannel", ShortsDateManager.addDate("@somechannel", "3 days ago").toString())
        // The web shelf gives the views
        assertEquals("1.2M views • 3 days ago", ShortsDateManager.addDate("1.2M views", "3 days ago").toString())
        assertEquals("3 days ago", ShortsDateManager.addDate(null, "3 days ago").toString())
        assertEquals("3 days ago", ShortsDateManager.addDate("", "3 days ago").toString())
    }

    /**
     * A channel name in Hebrew: the whole text is wrapped in bidi marks (see ServiceHelper.createInfo)
     */
    @Test
    fun dateGoesBeforeTheWrappedHandle() {
        val info = "\u202Bערוץ • @channel\u202C\u200E"

        assertEquals("\u202Bערוץ • 3 days ago • @channel\u202C\u200E", ShortsDateManager.addDate(info, "3 days ago").toString())
    }

    @Test
    fun shortNeverAppearsWithoutItsDate() {
        disableOtherLookups()
        val lookup = TestSubject<Map<String, Long>>() // ends when the test says
        mManager.resetForTesting { lookup }
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            HiddenVideoResolver(
                mContext,
                StreamedManagerEntryPoint.from(mContext),
                mManager,
                MembershipManager(mContext, dagger.Lazy { MembersDataEntryPoint.from(mContext) }),
                CollaborationManagerEntryPoint.from(mContext),
                dagger.Lazy { MembersDataEntryPoint.from(mContext) },
                { ChannelGroupFilterDataEntryPoint.from(mContext) }
            ).resolveGroup(TestFlows.just(createRow(createShort("short"))), createSection(MediaGroup.TYPE_SUBSCRIPTIONS)),
            { shown.add(it) }
        )

        // Held while the date is looked up
        assertTrue(shown.isEmpty())

        lookup.onNext(mapOf("short" to daysAgo(3)))
        lookup.onComplete()

        assertEquals(1, shown.size)
        assertEquals("Some Channel • 3 days ago • @somechannel", getInfo(shown[0], MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    /**
     * A short of a playlist has its date, a video has it too
     */
    @Test
    fun onlyShortsWithoutTheDateAreLookedUp() {
        mDates["short"] = daysAgo(3)

        resolve(createRow(createShort("short"), createShortWithDate("playlistShort"), createVideo("video")))

        assertEquals(listOf(listOf("short")), mLookups)
    }

    @Test
    fun dateIsLookedUpOnce() {
        mDates["short"] = daysAgo(3)
        mDates["private"] = 0L // the video has none

        resolve(createRow(createShort("short"), createShort("private")))
        resolve(createRow(createShort("short"), createShort("private"), createShort("new")))

        assertEquals(listOf(listOf("short", "private"), listOf("new")), mLookups)

        val row = createRow(createShort("short"), createShort("private"))
        val group = VideoGroup.from(row, createSection(MediaGroup.TYPE_HOME))

        assertEquals("Some Channel • 3 days ago • @somechannel", group.get(0)!!.getSecondTitle()!!.toString())
        assertEquals(SHELF_INFO, group.get(1)!!.getSecondTitle()!!.toString())
    }

    @Test
    fun cardsKeepTheirTextWhileOff() {
        mDates["short"] = daysAgo(3)
        resolve(createRow(createShort("short")))
        mLookups.clear()

        mMainUIData.setShortsDateEnabled(false)
        val row = createRow(createShort("short"), createShort("other"))
        resolve(row)

        assertTrue(mLookups.isEmpty())
        assertEquals(SHELF_INFO, getInfo(row, MediaGroup.TYPE_HOME))
    }

    @Test
    fun failedLookupShowsTheCardsAndIsTriedAgain() {
        mManager.resetForTesting { videoIds ->
            mLookups.add(videoIds!!)
            TestFlows.error(IllegalStateException("No network"))
        }
        val row = createRow(createShort("short"))

        val shown = resolve(row)
        resolve(row)

        assertEquals(1, shown.size)
        assertEquals(SHELF_INFO, getInfo(row, MediaGroup.TYPE_HOME))
        assertEquals(2, mLookups.size)
    }

    /**
     * A group continued with the videos of another one adds them again
     */
    @Test
    fun dateIsAddedOnce() {
        mDates["short"] = daysAgo(3)
        val row = createRow(createShort("short"))
        resolve(row)
        val home = createSection(MediaGroup.TYPE_HOME)

        val first = VideoGroup.from(row, home)
        val merged = VideoGroup.from(VideoGroup.from(home), first)
        val copied = VideoGroup.from(home)
        copied.add(Video.from(merged.get(0)!!))

        assertEquals("Some Channel • 3 days ago • @somechannel", merged.get(0)!!.getSecondTitle()!!.toString())
        assertEquals("Some Channel • 3 days ago • @somechannel", copied.get(0)!!.getSecondTitle()!!.toString())
    }

    @Test
    fun oldShortIsHiddenByHideOldVideos() {
        mOldVideosData.setPeriodMonths(12)
        mOldVideosData.setSectionEnabled(MediaGroup.TYPE_HOME, true)
        mOldVideosData.setEnabled(true)
        mDates["old"] = daysAgo(800)
        mDates["new"] = daysAgo(3)
        val row = createRow(createShort("old"), createShort("new"))
        resolve(row)

        val group = VideoGroup.from(row, createSection(MediaGroup.TYPE_HOME))

        assertEquals(1, group.getSize())
        assertEquals("new", group.get(0)!!.videoId)

        // Without the date nothing tells its age
        mMainUIData.setShortsDateEnabled(false)

        assertEquals(2, VideoGroup.from(row, createSection(MediaGroup.TYPE_HOME)).getSize())
    }

    @Test
    fun datesAreKeptOnDisk() {
        mDates["short"] = daysAgo(3)
        mDates["private"] = 0L
        resolve(createRow(createShort("short"), createShort("private")))

        mManager.saveDatesForTesting()
        mManager.restoreDatesForTesting()
        ShadowLooper.shadowMainLooper().idle()
        mLookups.clear()

        val row = createRow(createShort("short"), createShort("private"))
        resolve(row)

        // The one without a date is tried again next session
        assertEquals(listOf(listOf("private")), mLookups)
        assertEquals("Some Channel • 3 days ago • @somechannel", getInfo(row, MediaGroup.TYPE_HOME))
    }

    @Test
    fun brokenLinesOnDiskAreSkipped() {
        FileHelpers.stringToFile("old\t${daysAgo(3)}\nbroken\n\t123\nempty\t\nnodate\t0\n", mManager.getDatesFileForTesting())

        mManager.restoreDatesForTesting()
        ShadowLooper.shadowMainLooper().idle()
        resolve(createRow(createShort("old"), createShort("broken"), createShort("empty"), createShort("nodate")))

        assertEquals(listOf(listOf("broken", "empty", "nodate")), mLookups)
    }

    private fun lookup(videoIds: List<String>): Flow<Map<String, Long>> {
        mLookups.add(videoIds)
        val result = HashMap<String, Long>()

        for (videoId in videoIds) {
            mDates[videoId]?.let { result[videoId] = it }
        }

        return TestFlows.just(result)
    }

    private fun resolve(row: MediaGroup): List<MediaGroup> {
        val shown = ArrayList<MediaGroup>()
        TestFlows.subscribe(mManager.resolve(listOf(row))) { shown.add(row) }
        return shown
    }

    private fun getInfo(row: MediaGroup, sectionType: Int): String =
        VideoGroup.from(row, createSection(sectionType)).get(0)!!.getSecondTitle()!!.toString()

    private fun getDateText(ageMs: Long): String {
        val now = System.currentTimeMillis()
        return ShortsDateManager.getDateText(mContext, now - ageMs, now)
    }

    private fun daysAgo(days: Int): Long {
        // An hour more: the card text is made a moment later
        return System.currentTimeMillis() - days * DAY_MS - HOUR_MS
    }

    /**
     * Nothing else holds the cards (see HiddenVideoResolver)
     */
    private fun disableOtherLookups() {
        CollaborationsDataEntryPoint.from(mContext).setMode(SectionFilterData.MODE_SHOW)
        WatchLaterDataEntryPoint.from(mContext).setMode(SectionFilterData.MODE_SHOW)
        val aiSListData = AiSListFilterDataEntryPoint.from(mContext)

        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            aiSListData.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                aiSListData.setHideEnabled(list, section, false)
            }
        }
    }

    private fun deleteDatesFile() {
        val file: File = mManager.getDatesFileForTesting()

        if (file.exists()) {
            file.delete()
        }
    }

    private fun createSection(type: Int): BrowseSection =
        BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0)

    private fun createRow(vararg items: MediaItem): MediaGroup = TestMediaGroup(items.toList())

    /**
     * As a shelf of shorts gives it: no date
     */
    private fun createShort(videoId: String): MediaItem = createItem(videoId, SHELF_INFO, true, true)

    /**
     * As a playlist gives it: the views and the date in the lines
     */
    private fun createShortWithDate(videoId: String): MediaItem =
        createItem(videoId, "Some Channel • 5K views • 3 weeks ago", true, false)

    private fun createVideo(videoId: String): MediaItem {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.secondTitle = "Some Channel • 5K views • 3 weeks ago"
        return SimpleMediaItem.from(video)
    }

    /**
     * Only what the cards read, the rest is empty
     */
    private fun createItem(videoId: String, info: String, isShorts: Boolean, isDateMissing: Boolean): MediaItem {
        val values = HashMap<String, Any>()
        values["getVideoId"] = videoId
        values["getTitle"] = "Short $videoId"
        values["getSecondTitle"] = info
        values["isShorts"] = isShorts
        values["isDateMissing"] = isDateMissing
        // No Hide content filter looked at it (see MediaItem.getContentFlags): not the -1 of the other numbers
        values["getContentFlags"] = 0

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

    private class TestMediaGroup(private val mItems: List<MediaItem?>) : MediaGroup {
        override val type: Int
            get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?>
            get() = mItems

        override val title: String?
            get() = "Shorts"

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
        private const val SHELF_INFO = "Some Channel • @somechannel" // a TV shelf of shorts gives the channel and the handle
        private const val HOUR_MS = 60 * 60 * 1_000L
        private const val DAY_MS = 24 * HOUR_MS
    }
}
