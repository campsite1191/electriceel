package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.KeywordFilterData
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.KeywordFilterDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class GroupFillerTest {
    private lateinit var mFiller: GroupFiller
    private val mContinued = ArrayList<VideoGroup>()
    private lateinit var mKeywordData: KeywordFilterData
    private var mVideoNum = 0

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        GlobalPreferencesEntryPoint.from(context)
        mKeywordData = KeywordFilterDataEntryPoint.from(context)
        clearKeywords()
    }

    @After
    fun tearDown() {
        clearKeywords()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun shortRowIsShownOnceItIsFilled() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val page = TestSubject<MediaGroup>() // arrives when the test says
        val row = createRow(2)
        val shown = ArrayList<List<VideoGroup>>()

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) { group -> continueGroup(group, page) }.collect { shown.add(it) }
        }
        runCurrent()

        // Not with its few cards
        assertTrue(shown.isEmpty())

        page.onNext(createPage(3))
        page.onComplete()
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(5, shown[0][0].getSize())
    }

    @Test
    fun rowGetsPagesUntilItIsFull() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = createRow(2)
        val shown = ArrayList<List<VideoGroup>>()

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) { group -> continueGroup(group, TestSubject<MediaGroup>().apply { onNext(createPage(1)) }) }
                .collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(5, row.getSize())
        assertEquals(3, mContinued.size)
    }

    @Test
    fun hiddenVideosAreReplaced() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        mKeywordData.addKeyword("reaction")
        val row = VideoGroup.from(
            createMediaGroup(
                createVideo("Reaction"),
                createVideo("Trailer"),
                createVideo("Reaction"),
                createVideo("Reaction"),
                createVideo("Review"),
                createVideo("Reaction")
            ),
            HOME,
            0
        )
        val shown = ArrayList<List<VideoGroup>>()

        assertEquals(2, row.getSize())

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) {
                continueGroup(
                    it,
                    TestSubject<MediaGroup>().apply {
                        onNext(
                            createMediaGroup(
                                createVideo("Reaction"),
                                createVideo("Teaser"),
                                createVideo("Recap"),
                                createVideo("Reaction"),
                                createVideo("Interview")
                            )
                        )
                    }
                )
            }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(5, row.getSize())

        for (video in row.videos) {
            assertFalse(video.title!!.contains("Reaction"))
        }
    }

    /**
     * A row that lost its videos to the rows above (see DuplicateFilter)
     */
    @Test
    fun duplicatesAreReplaced() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val filter = DuplicateFilter()
        val page = createPage(MIN_SIZE)
        val first = VideoGroup.from(page, HOME, 0, filter)
        val second = VideoGroup.from(page, HOME, 1, filter) // the same videos
        val shown = ArrayList<List<VideoGroup>>()

        assertEquals(0, second.getSize())

        launch {
            mFiller.fill(listOf(first, second), MIN_SIZE) {
                continueGroup(it, TestSubject<MediaGroup>().apply { onNext(createPage(MIN_SIZE)) })
            }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(MIN_SIZE, first.getSize())
        assertEquals(MIN_SIZE, second.getSize())
        assertEquals(listOf(second), mContinued)
    }

    @Test
    fun fullRowIsShownAtOnce() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = createRow(MIN_SIZE)
        val shown = ArrayList<List<VideoGroup>>()

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) {
                continueGroup(it, TestSubject<MediaGroup>().apply { onNext(createPage(5)) })
            }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(MIN_SIZE, row.getSize())
        assertTrue(mContinued.isEmpty())
    }

    @Test
    fun rowAtTheEndOfItsFeedIsShownWithItsCards() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = createRow(2)
        val shown = ArrayList<List<VideoGroup>>()

        // As the continuation ends (see Coroutines.fromNullable)
        launch {
            mFiller.fill(listOf(row), MIN_SIZE) {
                continueGroup(it, TestSubject<MediaGroup>().apply { onError(IllegalStateException("fromNullable result is null")) })
            }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(2, row.getSize())
    }

    @Test
    fun failedPageDoesNotHoldTheRowsBack() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = createRow(2)
        val shown = ArrayList<List<VideoGroup>>()
        val errors = ArrayList<Throwable>()

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) {
                continueGroup(it, TestSubject<MediaGroup>().apply { onError(IllegalStateException("Unable to resolve host")) })
            }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(2, row.getSize())
        assertTrue(errors.isEmpty())
    }

    @Test
    fun slowPageHoldsTheRowsBackForALimitedTime() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val page = TestSubject<MediaGroup>() // never arrives
        val row = createRow(2)
        val shown = ArrayList<List<VideoGroup>>()

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) { group -> continueGroup(group, page) }.collect { shown.add(it) }
        }
        runCurrent()

        advanceTimeBy(GroupFiller.MAX_HOLD_MS - 1)

        assertTrue(shown.isEmpty())

        advanceTimeBy(1)
        runCurrent()

        assertEquals(1, shown.size)
        assertEquals(2, row.getSize())
        assertFalse(page.hasObservers())
    }

    @Test
    fun pagesStopWhenHideContentHidesEveryVideo() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        mKeywordData.addKeyword("reaction")
        val row = createRow(2)
        val shown = ArrayList<List<VideoGroup>>()

        launch {
            mFiller.fill(listOf(row), MIN_SIZE) {
                continueGroup(
                    it,
                    TestSubject<MediaGroup>().apply {
                        onNext(createMediaGroup(createVideo("Reaction"), createVideo("Reaction")))
                    }
                )
            }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertEquals(2, row.getSize())
        assertEquals(GroupFiller.MAX_PAGES, mContinued.size)

        // Nor once it's shown
        assertFalse(mFiller.shouldContinue(row, MIN_SIZE))
    }

    @Test
    fun rowsAreFilledTogetherAndShownInTheirOrder() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val firstPage = TestSubject<MediaGroup>()
        val secondPage = TestSubject<MediaGroup>()
        val first = createRow(2)
        val full = createRow(MIN_SIZE)
        val second = createRow(3)
        val shown = ArrayList<List<VideoGroup>>()

        launch {
            mFiller.fill(listOf(first, full, second), MIN_SIZE) { group ->
                continueGroup(group, if (group === first) firstPage else secondPage)
            }.collect { shown.add(it) }
        }
        runCurrent()

        // The second doesn't wait for the first to ask for its page
        assertEquals(listOf(first, second), mContinued)
        assertTrue(firstPage.hasObservers())
        assertTrue(secondPage.hasObservers())

        secondPage.onNext(createPage(2))
        secondPage.onComplete()
        runCurrent()

        assertTrue(shown.isEmpty())

        firstPage.onNext(createPage(3))
        firstPage.onComplete()
        advanceUntilIdle()

        assertEquals(listOf(listOf(first, full, second)), shown)
    }

    @Test
    fun cardsAreCountedOnce() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = createRow(3)

        assertTrue(mFiller.shouldContinue(row, MIN_SIZE))

        // The group collects its pages: 4 cards, not 3 + 4
        VideoGroup.from(row, createPage(1))

        assertTrue(mFiller.shouldContinue(row, MIN_SIZE))

        VideoGroup.from(row, createPage(1))

        assertFalse(mFiller.shouldContinue(row, MIN_SIZE))
    }

    @Test
    fun pagesAreCountedForEachGroup() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = createRow(2)
        val sameIdRow = createRow(2)
        sameIdRow.id = row.id // e.g. the suggestions of the next video

        for (i in 0 until GroupFiller.MAX_PAGES) {
            assertTrue(mFiller.shouldContinue(row, MIN_SIZE))
        }

        assertFalse(mFiller.shouldContinue(row, MIN_SIZE))
        assertTrue(mFiller.shouldContinue(sameIdRow, MIN_SIZE))
    }

    @Test
    fun groupWithoutContinuationIsNotContinued() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val row = VideoGroup.from(listOf(createVideo("Trailer"), createVideo("Review")))

        assertFalse(mFiller.shouldContinue(row, MIN_SIZE))
        assertFalse(mFiller.shouldContinue(null, MIN_SIZE))
    }

    @Test
    fun noRowsAreShownAtOnce() = runTest {
        mFiller = GroupFiller(StandardTestDispatcher(testScheduler))
        val shown = ArrayList<List<VideoGroup>>()
        val rows = emptyList<VideoGroup>()

        launch {
            mFiller.fill(rows, MIN_SIZE) { group -> continueGroup(group, TestSubject<MediaGroup>()) }.collect { shown.add(it) }
        }
        advanceUntilIdle()

        assertEquals(1, shown.size)
        assertSame(rows, shown[0])
    }

    private fun continueGroup(group: VideoGroup, page: TestSubject<MediaGroup>): kotlinx.coroutines.flow.Flow<MediaGroup> {
        mContinued.add(group)
        return page
    }

    private fun clearKeywords() {
        for (keyword in mKeywordData.getKeywords()) {
            mKeywordData.removeKeyword(keyword)
        }
    }

    private fun createRow(size: Int): VideoGroup = VideoGroup.from(createPage(size), HOME, 0)

    private fun createPage(size: Int): MediaGroup {
        val videos = arrayOfNulls<Video>(size)

        for (i in 0 until size) {
            videos[i] = createVideo("Video")
        }

        return createMediaGroup(*videos.requireNoNulls())
    }

    private fun createVideo(title: String): Video {
        val video = Video()
        video.videoId = "video" + mVideoNum++
        video.title = "$title ${video.videoId}"
        video.author = "Channel"
        return video
    }

    private fun createMediaGroup(vararg videos: Video): MediaGroup {
        val group = YouTubeMediaGroup(MediaGroup.TYPE_HOME)
        val items = ArrayList<MediaItem>()

        for (video in videos) {
            items.add(SimpleMediaItem.from(video))
        }

        group.setMediaItems(items)
        group.setTitle("Row")

        return group
    }

    companion object {
        private const val MIN_SIZE = 5
        private val HOME = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)
    }
}
