package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.FilterExclusionDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.manager.CollaborationManager.Answer
import com.campsite1191.cove.manager.CollaborationManager.Verdict
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import java.util.Collections
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CollaborationManagerTest {
    private lateinit var mManager: CollaborationManager
    private lateinit var mData: CollaborationsData
    private val mSearches = ArrayList<String?>()

    // What the search finds now, a test can change it (e.g. a channel too new to be found)
    private val mResults: MutableMap<String, List<String>> = HashMap(SEARCH_RESULTS)
    private val mHeldSearches: MutableMap<String, TestSubject<List<String>>> = HashMap()
    private var mIsSearchFailing = false
    private var mNowMs = 1_700_000_000_000L

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        mData = CollaborationsDataEntryPoint.from(context)
        setMode(mData, SectionFilterData.MODE_SHOW)
        mManager = CollaborationManagerEntryPoint.from(context)
        mManager.resetForTesting({ search(it) }, { mNowMs })
    }

    @After
    fun tearDown() {
        mData.setMode(SectionFilterData.MODE_SHOW)
        getExclusions().setExcluded(FilterExclusionData.FILTER_COLLABORATIONS, "UCsidemen", "Sidemen", false)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun bothSidesMustBeChannels() {
        assertEquals(true, judge(COLLABORATION, "Sidemen", "Jesser").isCollaboration)
        assertEquals(false, judge("Live Aid and Friends", "Live Aid").isCollaboration)
        assertEquals(false, judge("Friends and Live Aid", "Live Aid").isCollaboration)
    }

    @Test
    fun oneChannelWithAndInItsNameIsNotACollaboration() {
        val known = HashMap<String, Boolean>()
        known[DUO] = true
        known["Dan"] = true
        known["Phil"] = true

        assertEquals(false, CollaborationManager.judge(DUO) { name -> known[name] }.isCollaboration)
    }

    @Test
    fun namesAreNeededInOrder() {
        val known = HashMap<String, Boolean>()

        assertEquals(COLLABORATION, CollaborationManager.judge(COLLABORATION) { name -> known[name] }.neededName)

        known[COLLABORATION] = false
        assertEquals("Sidemen", CollaborationManager.judge(COLLABORATION) { name -> known[name] }.neededName)

        known["Sidemen"] = true
        assertEquals("Jesser", CollaborationManager.judge(COLLABORATION) { name -> known[name] }.neededName)

        known["Jesser"] = true
        val verdict = CollaborationManager.judge(COLLABORATION) { name -> known[name] }
        assertEquals(true, verdict.isCollaboration)
        assertNull(verdict.neededName)
    }

    @Test
    fun secondSideIsSkippedWhenTheFirstIsNoChannel() {
        val known = HashMap<String, Boolean>()
        known["Friends and Live Aid"] = false
        known["Friends"] = false

        assertEquals(false, CollaborationManager.judge("Friends and Live Aid") { name -> known[name] }.isCollaboration)
    }

    @Test
    fun eachAndIsTried() {
        // A collaborator with "and" in its own name
        val author = "Rock and Roll and Jesser"
        val known = HashMap<String, Boolean>()
        known[author] = false

        assertEquals("Rock", CollaborationManager.judge(author) { name -> known[name] }.neededName)

        known["Rock"] = false
        assertEquals("Rock and Roll", CollaborationManager.judge(author) { name -> known[name] }.neededName)

        known["Rock and Roll"] = true
        known["Jesser"] = true
        assertEquals(true, CollaborationManager.judge(author) { name -> known[name] }.isCollaboration)
    }

    @Test
    fun onlyTheEnglishAndIsACandidate() {
        assertTrue(CollaborationManager.isCandidate(COLLABORATION))
        assertFalse(CollaborationManager.isCandidate("Sidemen y Jesser"))
        assertFalse(CollaborationManager.isCandidate("Sidemen & Jesser"))
        assertFalse(CollaborationManager.isCandidate("Brandon Andrews"))
        assertFalse(CollaborationManager.isCandidate("Sidemen"))
        assertFalse(CollaborationManager.isCandidate(null))

        // Never looked up
        assertEquals(false, CollaborationManager.judge("Sidemen") { null }.isCollaboration)
    }

    @Test
    fun channelNamesAreTheSidesOfEachAnd() {
        assertEquals(listOf("Sidemen", "Jesser"), CollaborationManager.getChannelNames(COLLABORATION))
        assertEquals(
            listOf("Rock", "Roll and Jesser", "Rock and Roll", "Jesser"),
            CollaborationManager.getChannelNames("Rock and Roll and Jesser")
        )
        assertTrue(CollaborationManager.getChannelNames("Sidemen").isEmpty())
        assertTrue(CollaborationManager.getChannelNames(null).isEmpty())
    }

    @Test
    fun onlyTheExactNameIsAChannel() {
        assertTrue(CollaborationManager.containsName(listOf("Team Jesser", "JESSER "), "Jesser"))
        assertTrue(CollaborationManager.containsName(Collections.singletonList("Live Aid"), "Live Aid"))
        assertFalse(CollaborationManager.containsName(listOf("Jesser Gaming", "Team Jesser"), "Jesser"))
        assertFalse(CollaborationManager.containsName(Collections.emptyList(), "Jesser"))
    }

    @Test
    fun namesAreSearchedOnce() {
        assertTrue(resolve(COLLABORATION))
        assertEquals(listOf(COLLABORATION, "Sidemen", "Jesser"), mSearches)
        assertEquals(true, mManager.getCachedResult(COLLABORATION))

        // Known now
        assertTrue(resolve(COLLABORATION))
        assertEquals(3, mSearches.size)
    }

    /**
     * The channel the uploader collaborated with (see AiSListManager)
     */
    @Test
    fun otherSideOfCollaborationIsFound() {
        assertEquals("Jesser", CollaborationManager.getOtherChannelName(COLLABORATION, "sidemen"))
        assertEquals("Sidemen", CollaborationManager.getOtherChannelName(COLLABORATION, "Jesser"))
        assertEquals("Rock and Roll", CollaborationManager.getOtherChannelName("Rock and Roll and Jesser", "Jesser"))
        assertNull(CollaborationManager.getOtherChannelName(COLLABORATION, "MoreSidemen"))
        assertNull(CollaborationManager.getOtherChannelName("Sidemen", "Sidemen"))
        assertNull(CollaborationManager.getOtherChannelName(COLLABORATION, null))
    }

    @Test
    fun namesAreSearchedAtOnce() {
        val wholeSearch = TestSubject<List<String>>() // ends when the test says
        mManager.resetForTesting { query -> if (COLLABORATION == query) wholeSearch else search(query) }
        val done = ArrayList<Boolean>()

        TestFlows.subscribe(mManager.resolve(Collections.singletonList(COLLABORATION))) { done.add(it) }

        // The sides don't wait for the whole name
        assertEquals(listOf("Sidemen", "Jesser"), mSearches)
        assertTrue(done.isEmpty())

        wholeSearch.onNext(SEARCH_RESULTS[COLLABORATION]!!)
        wholeSearch.onComplete()

        assertEquals(Collections.singletonList(true), done)
        assertEquals(true, mManager.getCachedResult(COLLABORATION))
    }

    /**
     * Its sides are searched together with it: they aren't needed in the end, but they're kept
     */
    @Test
    fun duoChannelIsSearchedWithItsSides() {
        assertTrue(resolve(DUO))

        assertEquals(listOf(DUO, "Dan", "Phil"), mSearches)
        assertEquals(false, mManager.getCachedResult(DUO))
    }

    @Test
    fun namesAreSharedBetweenCards() {
        assertTrue(resolve(COLLABORATION, "Jesser and Sidemen"))

        // "Sidemen" and "Jesser" aren't searched again
        assertEquals(listOf(COLLABORATION, "Sidemen", "Jesser", "Jesser and Sidemen"), mSearches)
        assertEquals(true, mManager.getCachedResult("Jesser and Sidemen"))
    }

    @Test
    fun failedSearchIsNotRepeated() {
        mIsSearchFailing = true

        // Completes all the same: the cards are shown
        assertTrue(resolve(COLLABORATION))
        assertTrue(resolve(COLLABORATION))

        // Each name once, all at once
        assertEquals(listOf(COLLABORATION, "Sidemen", "Jesser"), mSearches)
        assertNull(mManager.getCachedResult(COLLABORATION))
    }

    @Test
    fun runningSearchIsShared() {
        val firstSearch = TestSubject<List<String>>() // ends when the test says
        val started = ArrayList<String?>()
        mManager.resetForTesting { query ->
            started.add(query)
            if (COLLABORATION == query) firstSearch else search(query)
        }

        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve(Collections.singletonList(COLLABORATION))) { done.add(it) }
        TestFlows.subscribe(mManager.resolve(Collections.singletonList(COLLABORATION))) { done.add(it) }

        assertTrue(done.isEmpty())

        firstSearch.onNext(SEARCH_RESULTS[COLLABORATION]!!)
        firstSearch.onComplete()

        assertEquals(listOf(true, true), done)
        assertEquals(listOf<String?>(COLLABORATION, "Sidemen", "Jesser"), started)
    }

    @Test
    fun knownCollaborationIsHiddenOnlyInPickedSections() {
        learn(COLLABORATION)
        setMode(mData, SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("collab", COLLABORATION))
        home.add(createVideo("solo", "Sidemen"))

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createVideo("collab", COLLABORATION))

        assertEquals(1, home.getSize())
        assertEquals("solo", home.get(0)!!.videoId)
        assertEquals(1, gaming.getSize())
        assertFalse(gaming.get(0)!!.isCollaboration)
    }

    /**
     * One of its channels is excluded from the hiding in the context menu (see FilterExclusionData): the card only has "X and Y"
     */
    @Test
    fun collaborationWithAnExcludedChannelIsMarkedInHideMode() {
        learn(COLLABORATION)
        learn("Phil and Jesser")
        setMode(mData, SectionFilterData.MODE_HIDE)
        getExclusions().setExcluded(FilterExclusionData.FILTER_COLLABORATIONS, "UCsidemen", "Sidemen", true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("collab", COLLABORATION))
        home.add(createVideo("other", "Phil and Jesser"))

        assertEquals(1, home.getSize())
        assertEquals("collab", home.get(0)!!.videoId)
        assertTrue(home.get(0)!!.isCollaboration)
    }

    @Test
    fun knownCollaborationIsMarkedInMarkMode() {
        learn(COLLABORATION)
        learn(DUO)
        setMode(mData, SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("collab", COLLABORATION))
        home.add(createVideo("duo", DUO))

        assertEquals(2, home.getSize())
        assertTrue(home.get(0)!!.isCollaboration)
        assertFalse(home.get(1)!!.isCollaboration)
    }

    @Test
    fun showModeLeavesCollaborationsAlone() {
        learn(COLLABORATION)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("collab", COLLABORATION))

        assertEquals(1, home.getSize())
        assertFalse(home.get(0)!!.isCollaboration)
    }

    /**
     * The names are looked up before the group is created (see HiddenVideoResolverTest)
     */
    @Test
    fun groupOnlyReadsTheCache() {
        setMode(mData, SectionFilterData.MODE_HIDE)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("collab", COLLABORATION))

        assertEquals(1, home.getSize())
        assertTrue(mSearches.isEmpty()) // the group only reads the cache
    }

    /**
     * A channel days old isn't found by its name yet (e.g. "Will Tenny" in its first collaboration), later it is
     */
    @Test
    fun newChannelIsFoundOnceItsAnswerIsStale() {
        mResults["Jesser"] = listOf("Jesser Gaming", "Team Jesser")
        learn(COLLABORATION)
        assertEquals(false, mManager.getCachedResult(COLLABORATION))
        mResults["Jesser"] = SEARCH_RESULTS["Jesser"]!!

        mNowMs += CollaborationManager.RECHECK_MS - 1
        assertTrue(resolve(COLLABORATION))
        assertTrue(mSearches.isEmpty())

        mNowMs += 1
        assertTrue(resolve(COLLABORATION))

        // The "not a channel" answers the verdict read
        assertEquals(listOf(COLLABORATION, "Jesser"), mSearches)
        assertEquals(true, mManager.getCachedResult(COLLABORATION))

        // Fresh again
        assertTrue(resolve(COLLABORATION))
        assertEquals(2, mSearches.size)
    }

    @Test
    fun staleAnswersAreSearchedAgainOneAtATimeAfterTheCardsAreShown() {
        mResults["Jesser"] = Collections.singletonList("Jesser Gaming")
        learn(COLLABORATION)
        mResults["Jesser"] = SEARCH_RESULTS["Jesser"]!!
        mNowMs += CollaborationManager.RECHECK_MS
        val wholeSearch = hold(COLLABORATION)

        // The cards don't wait, a second load doesn't add a search
        assertTrue(resolve(COLLABORATION))
        assertTrue(resolve(COLLABORATION))
        assertEquals(false, mManager.getCachedResult(COLLABORATION))
        assertEquals(Collections.singletonList(COLLABORATION), mSearches)

        wholeSearch.onNext(SEARCH_RESULTS[COLLABORATION]!!)
        wholeSearch.onComplete()

        assertEquals(listOf(COLLABORATION, "Jesser"), mSearches)
        assertEquals(true, mManager.getCachedResult(COLLABORATION))
    }

    @Test
    fun channelIsNotSearchedAgain() {
        learn(COLLABORATION)
        mNowMs += 10 * CollaborationManager.RECHECK_MS

        assertTrue(resolve(COLLABORATION))

        // Only the whole name, not a channel
        assertEquals(Collections.singletonList(COLLABORATION), mSearches)
        assertEquals(true, mManager.getCachedResult(COLLABORATION))
    }

    @Test
    fun failedSearchKeepsTheStaleAnswer() {
        mResults["Jesser"] = Collections.singletonList("Jesser Gaming")
        learn(COLLABORATION)
        mNowMs += CollaborationManager.RECHECK_MS
        mIsSearchFailing = true

        assertTrue(resolve(COLLABORATION))
        assertTrue(resolve(COLLABORATION))

        // Each once this session, the queue goes on after a failure
        assertEquals(listOf(COLLABORATION, "Jesser"), mSearches)
        assertEquals(false, mManager.getCachedResult(COLLABORATION))
    }

    @Test
    fun answersAreSavedWithTheirTime() {
        val answers = LinkedHashMap<String, Answer>()
        answers["sidemen"] = Answer(true, 5)
        answers["jesser"] = Answer(false, 7)

        val content = CollaborationManager.writeNames(answers)
        assertEquals("sidemen\t1\t5\njesser\t0\t7\n", content)

        val read = LinkedHashMap<String, Answer>()
        read["jesser"] = Answer(true, 9) // searched while the file was read
        CollaborationManager.readNames(content, read)

        assertEquals(listOf("jesser", "sidemen"), ArrayList(read.keys))
        assertTrue(read.getValue("sidemen").isChannel)
        assertEquals(5, read.getValue("sidemen").checkedMs)
        assertTrue(read.getValue("jesser").isChannel)
        assertEquals(9, read.getValue("jesser").checkedMs)
    }

    /**
     * Saved before the answers had a time, or with a broken one: its "not a channel" is searched again
     */
    @Test
    fun answerWithoutItsTimeIsStale() {
        val read = LinkedHashMap<String, Answer>()
        CollaborationManager.readNames("will tenny\t0\nwill tennyson\t1\nbroken\t0\tsoon\nunknown\t2\t5\n\n", read)

        assertTrue(read.getValue("will tenny").isStale(mNowMs))
        assertFalse(read.getValue("will tennyson").isStale(mNowMs))
        assertTrue(read.getValue("broken").isStale(mNowMs))
        assertNull(read["unknown"])
    }

    @Test
    fun answerFromTheFutureIsStale() {
        assertTrue(Answer(false, mNowMs + 1).isStale(mNowMs))
        assertFalse(Answer(false, mNowMs).isStale(mNowMs))
        assertFalse(Answer(true, 0).isStale(mNowMs))
    }

    /**
     * The search of the name ends when the test says
     */
    private fun hold(query: String): TestSubject<List<String>> {
        val search = TestSubject<List<String>>()
        mHeldSearches[query] = search
        return search
    }

    private fun search(query: String?): Flow<List<String>> {
        mSearches.add(query)
        val held = query?.let { mHeldSearches[it] }

        if (held != null) {
            return held
        }

        if (mIsSearchFailing) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        val names = query?.let { mResults[it] }

        return TestFlows.just(names ?: Collections.emptyList())
    }

    /**
     * @return the lookups ended
     */
    private fun resolve(vararg authors: String): Boolean {
        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve(authors.toList())) { done.add(it) }
        return done == Collections.singletonList(true)
    }

    /**
     * Looks the card up, then forgets the searches made
     */
    private fun learn(author: String) {
        resolve(author)
        mSearches.clear()
    }

    private fun judge(author: String, vararg channels: String): Verdict {
        val names = channels.toList()

        return CollaborationManager.judge(author) { name -> names.contains(name) }
    }

    private fun createGroup(type: Int): VideoGroup =
        VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

    private fun getExclusions(): FilterExclusionData = FilterExclusionDataEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun createVideo(videoId: String, author: String): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.author = author
        video.secondTitle = "$author • 5K views • 3 weeks ago"
        return video
    }

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(data: SectionFilterData, mode: Int) {
        data.setMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    private companion object {
        private const val COLLABORATION = "Sidemen and Jesser"
        private const val DUO = "Dan and Phil" // one channel

        // What the channel search finds: similar channels too, the exact name only for real channels
        private val SEARCH_RESULTS: Map<String, List<String>> = mapOf(
            "Sidemen and Jesser" to listOf("Sidemen", "Jesser", "Sidemen Reacts"),
            "Sidemen" to listOf("Sidemen", "MoreSidemen", "SidemenReacts"),
            "Jesser" to listOf("Jesser", "Team Jesser", "Jesser Gaming"),
            "Dan and Phil" to listOf("Dan and Phil", "DanAndPhilGAMES"),
            "Dan" to listOf("Dan", "Dan TDM"),
            "Phil" to listOf("Phil", "Phil Swift"),
            "Live Aid and Friends" to listOf("Live Aid"),
            "Live Aid" to listOf("Live Aid", "LIVE AID 85"),
            "Friends" to listOf("Friends TV", "Friends Forever")
        )
    }
}
