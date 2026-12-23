package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.FilterExclusionDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.di.WatchLaterEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class WatchLaterManagerTest {
    private val mWatchLater = HashMap<String, List<String>>()
    private val mLoads = ArrayList<String>() // the account of each load
    private lateinit var mManager: WatchLaterManager
    private lateinit var mData: WatchLaterData
    private var mAccount: String? = ACCOUNT
    private var mIsNetworkDown = false
    private var mPendingLoad: TestSubject<List<String>>? = null // the next loads end when the test says

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        mData = WatchLaterDataEntryPoint.from(context)
        setMode(mData, SectionFilterData.MODE_SHOW)
        mWatchLater[ACCOUNT] = listOf("later1", "later2")
        mWatchLater[OTHER_ACCOUNT] = listOf("other1")
        mManager = WatchLaterEntryPoint.from(context)
        mManager.resetForTesting({ load() }, { mAccount })
    }

    @After
    fun tearDown() {
        mData.setMode(SectionFilterData.MODE_SHOW)
        getExclusions().setExcluded(FilterExclusionData.FILTER_WATCH_LATER, null, "Climbing", false)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun listIsReadOnce() {
        assertTrue(resolve())
        assertTrue(mManager.contains("later1"))
        assertTrue(mManager.contains("later2"))
        assertFalse(mManager.contains("other1"))

        // Known now
        assertTrue(resolve())
        assertEquals(listOf(ACCOUNT), mLoads)
    }

    @Test
    fun signedOutHasNoWatchLater() {
        mAccount = null

        assertTrue(resolve())

        assertTrue(mLoads.isEmpty())
        assertFalse(mManager.contains("later1"))
    }

    @Test
    fun runningLoadIsShared() {
        val load = TestSubject<List<String>>()
        mPendingLoad = load

        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }

        // Held while it's read
        assertTrue(done.isEmpty())

        load.onNext(mWatchLater.getValue(ACCOUNT))
        load.onComplete()

        assertEquals(listOf(true, true), done)
        assertEquals(1, mLoads.size)
        assertTrue(mManager.contains("later1"))
    }

    @Test
    fun failedLoadShowsTheCardsAndIsNotRepeatedAtOnce() {
        mIsNetworkDown = true

        // Completes all the same: the cards are shown
        assertTrue(resolve())
        assertTrue(resolve())

        assertEquals(1, mLoads.size)
        assertFalse(mManager.contains("later1"))
    }

    @Test
    fun oldListIsUsedWhileItsReadAgain() {
        assertTrue(resolve())
        mManager.setLoadedTimeForTesting(16 * MINUTE_MS)
        val refresh = TestSubject<List<String>>()
        mPendingLoad = refresh

        // Not held by the refresh
        assertTrue(resolve())
        assertTrue(mManager.contains("later1"))
        assertEquals(2, mLoads.size)

        refresh.onNext(listOf("later3"))
        refresh.onComplete()

        assertTrue(mManager.contains("later3"))
        assertFalse(mManager.contains("later1"))
    }

    @Test
    fun freshListIsNotReadAgain() {
        assertTrue(resolve())
        mManager.setLoadedTimeForTesting(14 * MINUTE_MS)

        assertTrue(resolve())

        assertEquals(1, mLoads.size)
    }

    @Test
    fun eachAccountHasItsList() {
        assertTrue(resolve())

        mAccount = OTHER_ACCOUNT

        // The first account's list isn't the second's
        assertFalse(mManager.contains("later1"))

        assertTrue(resolve())

        assertTrue(mManager.contains("other1"))
        assertFalse(mManager.contains("later1"))
        assertEquals(listOf(ACCOUNT, OTHER_ACCOUNT), mLoads)
    }

    @Test
    fun listOfAnAccountLeftWhileItLoadedIsDropped() {
        val load = TestSubject<List<String>>()
        mPendingLoad = load
        TestFlows.subscribe(mManager.resolve())

        mAccount = OTHER_ACCOUNT
        load.onNext(mWatchLater.getValue(ACCOUNT))
        load.onComplete()

        mAccount = ACCOUNT
        assertFalse(mManager.contains("later1"))
    }

    @Test
    fun editsInTheAppCountAtOnce() {
        assertTrue(resolve())

        edit(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, "new", true)
        edit(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, "later1", false)
        // Another playlist
        edit("PLother", "later2", false)

        assertTrue(mManager.contains("new"))
        assertFalse(mManager.contains("later1"))
        assertTrue(mManager.contains("later2"))
        assertEquals(1, mLoads.size)
    }

    @Test
    fun editsAreReportedForTheCards() {
        val reported = ArrayList<String>()
        mManager.setOnChanged { changes ->
            for ((key, value) in changes) {
                reported.add(key + if (value) "+" else "-")
            }
        }

        edit(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, "new", true)
        edit(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, "later1", false)
        edit("PLother", "later2", true)

        mManager.setOnChanged(null)
        assertEquals(listOf("new+", "later1-"), reported)
    }

    @Test
    fun editsDuringALoadAreKept() {
        val load = TestSubject<List<String>>()
        mPendingLoad = load
        TestFlows.subscribe(mManager.resolve())

        // Saved after the list was read on the server
        edit(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, "new", true)
        edit(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, "later1", false)

        load.onNext(mWatchLater.getValue(ACCOUNT))
        load.onComplete()

        assertTrue(mManager.contains("new"))
        assertFalse(mManager.contains("later1"))
        assertTrue(mManager.contains("later2"))
    }

    /**
     * YouTube removed the watched videos: the list is read again at once, though it's fresh
     */
    @Test
    fun reloadReadsTheListAgain() {
        setMode(mData, SectionFilterData.MODE_MARK)
        assertTrue(resolve())
        mWatchLater[ACCOUNT] = listOf("later2")

        mManager.reload()

        assertEquals(2, mLoads.size)
        assertFalse(mManager.contains("later1"))
        assertTrue(mManager.contains("later2"))
    }

    /**
     * The load running then might have read the list as it was: what it read is dropped, and it's read again after it
     */
    @Test
    fun reloadDuringALoadReadsItAgainAfter() {
        setMode(mData, SectionFilterData.MODE_MARK)
        val load = TestSubject<List<String>>()
        mPendingLoad = load
        TestFlows.subscribe(mManager.resolve())
        mPendingLoad = null
        mWatchLater[ACCOUNT] = listOf("later2")

        mManager.reload()

        assertEquals(1, mLoads.size)

        load.onNext(listOf("later1", "later2"))
        load.onComplete()

        assertEquals(2, mLoads.size)
        assertFalse(mManager.contains("later1"))
        assertTrue(mManager.contains("later2"))
    }

    /**
     * Nothing needs the list while the setting shows them: it's read again at its next use
     */
    @Test
    fun reloadInShowModeWaitsForTheNextUse() {
        assertTrue(resolve())
        mWatchLater[ACCOUNT] = listOf("later2")

        mManager.reload()

        assertEquals(1, mLoads.size)

        // The old list is used while it's read again
        assertTrue(resolve())

        assertEquals(2, mLoads.size)
        assertFalse(mManager.contains("later1"))
        assertTrue(mManager.contains("later2"))
    }

    @Test
    fun signedOutReloadReadsNothing() {
        setMode(mData, SectionFilterData.MODE_MARK)
        mAccount = null

        mManager.reload()

        assertTrue(mLoads.isEmpty())
    }

    @Test
    fun menusKnowItOnlyWhileTheSettingIsOn() {
        assertTrue(resolve())

        // The list isn't kept fresh while the setting is off
        assertFalse(mManager.isInWatchLater("later1"))

        setMode(mData, SectionFilterData.MODE_MARK)

        assertTrue(mManager.isInWatchLater("later1"))
        assertFalse(mManager.isInWatchLater("other1"))
    }

    @Test
    fun videoIsHiddenOnlyInPickedSections() {
        assertTrue(resolve())
        setMode(mData, SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("later1"))
        home.add(createVideo("fresh"))

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createVideo("later1"))

        assertEquals(1, home.getSize())
        assertEquals("fresh", home.get(0)!!.videoId)
        assertEquals(1, gaming.getSize())
        assertFalse(gaming.get(0)!!.isInWatchLater)
    }

    /**
     * Its channel is excluded from the hiding in the context menu (see FilterExclusionData)
     */
    @Test
    fun videoOfAnExcludedChannelIsMarkedInHideMode() {
        assertTrue(resolve())
        setMode(mData, SectionFilterData.MODE_HIDE)
        getExclusions().setExcluded(FilterExclusionData.FILTER_WATCH_LATER, null, "Climbing", true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("later1", "Climbing"))
        home.add(createVideo("later2"))

        assertEquals(1, home.getSize())
        assertEquals("later1", home.get(0)!!.videoId)
        assertTrue(home.get(0)!!.isInWatchLater)
    }

    @Test
    fun videoIsMarkedInMarkMode() {
        assertTrue(resolve())
        setMode(mData, SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("later1"))
        home.add(createVideo("fresh"))

        assertEquals(2, home.getSize())
        assertTrue(home.get(0)!!.isInWatchLater)
        assertFalse(home.get(1)!!.isInWatchLater)
    }

    @Test
    fun showModeLeavesThemAlone() {
        assertTrue(resolve())

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("later1"))

        assertEquals(1, home.getSize())
        assertFalse(home.get(0)!!.isInWatchLater)
    }

    @Test
    fun watchLaterPlaylistItselfIsLeftAlone() {
        assertTrue(resolve())
        setMode(mData, SectionFilterData.MODE_HIDE)

        // e.g. the Watch later row of Home: its cards play in the playlist
        val home = createGroup(MediaGroup.TYPE_HOME)
        val inPlaylist = createVideo("later1")
        inPlaylist.playlistId = WatchLaterManager.WATCH_LATER_PLAYLIST_ID
        home.add(inPlaylist)

        assertEquals(1, home.getSize())
        assertFalse(home.get(0)!!.isInWatchLater)
        val inOtherPlaylist = createVideo("later1")
        inOtherPlaylist.playlistId = "PLother"
        assertFalse(WatchLaterManager.isWatchLaterPlaylist(home, inOtherPlaylist))
    }

    /**
     * Its sidebar section, where every video is in it, isn't one of the setting's sections
     */
    @Test
    fun watchLaterSectionIsLeftAlone() {
        assertTrue(resolve())
        setMode(mData, SectionFilterData.MODE_HIDE)
        mData.setMode(MediaGroup.TYPE_WATCH_LATER, SectionFilterData.MODE_HIDE)

        val watchLater = createGroup(MediaGroup.TYPE_WATCH_LATER)
        watchLater.add(createVideo("later1"))

        assertEquals(1, watchLater.getSize())
        assertFalse(watchLater.get(0)!!.isInWatchLater)
        assertFalse(mData.isFilteredSection(MediaGroup.TYPE_WATCH_LATER))
        assertTrue(mData.isFilteredSection(MediaGroup.TYPE_USER_PLAYLISTS))
    }

    /**
     * The list is read before the group is created (see HiddenVideoResolverTest)
     */
    @Test
    fun groupOnlyReadsTheList() {
        setMode(mData, SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("later1"))

        assertEquals(1, home.getSize())
        assertTrue(mLoads.isEmpty())
    }

    private fun load(): Flow<List<String>> {
        mLoads.add(mAccount!!)

        val pending = mPendingLoad
        if (pending != null) {
            return pending
        }

        if (mIsNetworkDown) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        return TestFlows.just(mWatchLater.getValue(mAccount!!))
    }

    /**
     * @return the list is known or can't be read
     */
    private fun resolve(): Boolean {
        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }
        return done == listOf(true)
    }

    private fun edit(playlistId: String, videoId: String, isAdded: Boolean) {
        mManager.onPlaylistEdited(playlistId, createVideo(videoId), isAdded)
    }

    private fun createGroup(type: Int): VideoGroup =
        VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

    private fun createVideo(videoId: String, author: String = "Channel"): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.author = author
        video.secondTitle = "$author • 5K views • 3 weeks ago"
        return video
    }

    private fun getExclusions(): FilterExclusionData =
        FilterExclusionDataEntryPoint.from(RuntimeEnvironment.getApplication())

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(data: SectionFilterData, mode: Int) {
        data.setMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    companion object {
        private const val ACCOUNT = "one@example.com"
        private const val OTHER_ACCOUNT = "two@example.com"
        private const val MINUTE_MS = 60 * 1_000L
    }
}
