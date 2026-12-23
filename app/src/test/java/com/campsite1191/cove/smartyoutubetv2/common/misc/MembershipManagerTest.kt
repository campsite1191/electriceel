package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import java.util.concurrent.TimeUnit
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

/**
 * The account's memberships, read before the first members' cards are shown (see MembershipManager, MembersData.onMembershipsRead)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class MembershipManagerTest {
    private val mContext: Context = RuntimeEnvironment.getApplication()

    // The channels each account is a member of
    private val mMemberships = HashMap<String, List<String>>()
    private val mReads = ArrayList<String>() // the account of each read
    private lateinit var mManager: MembershipManager
    private var mAccount: String? = ACCOUNT
    private var mIsNetworkDown = false
    private var mPendingRead: TestSubject<List<String>>? = null // the next reads end when the test says

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        clearSaved()
        AppPrefsEntryPoint.from(mContext).onAccountChanged(null) // the anonymous account
        mMemberships[ACCOUNT] = listOf(CHANNEL)
        mMemberships[OTHER_ACCOUNT] = emptyList()
        mManager = MembershipManager(mContext, dagger.Lazy { MembersDataEntryPoint.from(mContext) })
        mManager.resetForTesting({ read() }, { mAccount })
    }

    @After
    fun tearDown() {
        clearSaved()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        val prefs: AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
        val key = MembersData::class.java.simpleName
        prefs.setData(key, "")
        prefs.setData("anonymous_$key", "")
    }

    @Test
    fun memberSeesThem() {
        assertTrue(resolve())

        assertEquals(SectionFilterData.MODE_SHOW, getData().getMode())
        assertEquals(listOf(ACCOUNT), mReads)
    }

    @Test
    fun notMemberDoesNot() {
        mAccount = OTHER_ACCOUNT

        assertTrue(resolve())

        assertEquals(SectionFilterData.MODE_HIDE, getData().getMode())
    }

    /**
     * Once in a run: a member of none isn't asked again at each group
     */
    @Test
    fun readOncePerAccount() {
        mAccount = OTHER_ACCOUNT

        resolve()
        resolve()

        assertEquals(listOf(OTHER_ACCOUNT), mReads)
    }

    @Test
    fun signedOutReadsNothing() {
        mAccount = null

        assertTrue(resolve())

        assertTrue(mReads.isEmpty())
        assertEquals(SectionFilterData.MODE_HIDE, getData().getMode())
    }

    /**
     * Shown or marked, they're on the cards already
     */
    @Test
    fun readOnlyWhileHidden() {
        getData().setMode(SectionFilterData.MODE_MARK)

        assertTrue(resolve())

        assertTrue(mReads.isEmpty())
        assertEquals(SectionFilterData.MODE_MARK, getData().getMode())
    }

    @Test
    fun runningReadIsShared() {
        val read = TestSubject<List<String>>()
        mPendingRead = read

        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }

        // Held while they're read
        assertTrue(done.isEmpty())

        read.onNext(mMemberships.getValue(ACCOUNT))
        read.onComplete()

        assertEquals(listOf(true, true), done)
        assertEquals(1, mReads.size)
        assertEquals(SectionFilterData.MODE_SHOW, getData().getMode())
    }

    /**
     * A failed read changes nothing, and isn't repeated at once: the cards are shown as the setting is
     */
    @Test
    fun failedReadChangesNothing() {
        mIsNetworkDown = true

        assertTrue(resolve())
        assertTrue(resolve())

        assertEquals(1, mReads.size)
        assertEquals(SectionFilterData.MODE_HIDE, getData().getMode())
    }

    /**
     * Another read turns it on (e.g. of the next group)
     */
    @Test
    fun failedReadIsRetriedLater() {
        mIsNetworkDown = true
        resolve()
        mIsNetworkDown = false
        mManager.setFailedTimeForTesting(2 * MINUTE_MS)

        assertTrue(resolve())

        assertEquals(2, mReads.size)
        assertEquals(SectionFilterData.MODE_SHOW, getData().getMode())
    }

    /**
     * A slow read holds the cards 5 s at most. It goes on, and applies to the cards after.
     */
    @Test
    fun slowReadHoldsTheCardsForAWhileOnly() {
        val read = TestSubject<List<String>>()
        mPendingRead = read

        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)

        assertEquals(listOf(true), done)
        assertEquals(SectionFilterData.MODE_HIDE, getData().getMode())

        read.onNext(mMemberships.getValue(ACCOUNT))
        read.onComplete()

        assertEquals(SectionFilterData.MODE_SHOW, getData().getMode())
    }

    /**
     * The setting is the account's picked now: the read of the one left doesn't change it
     */
    @Test
    fun readOfAnAccountLeftIsDropped() {
        val read = TestSubject<List<String>>()
        mPendingRead = read
        TestFlows.subscribe(mManager.resolve())

        mAccount = OTHER_ACCOUNT
        read.onNext(mMemberships.getValue(ACCOUNT))
        read.onComplete()

        assertEquals(SectionFilterData.MODE_HIDE, getData().getMode())

        // The one left is read again when picked again
        mAccount = ACCOUNT
        mPendingRead = null

        assertTrue(resolve())
        assertEquals(SectionFilterData.MODE_SHOW, getData().getMode())
    }

    @Test
    fun neededForMembersCardsWhileHidden() {
        val members = listOf(createGroup(createMembersVideo("members1"), createVideo("video1")))
        val others = listOf(createGroup(createVideo("video1")))

        assertTrue(mManager.isNeededFor(members))
        assertFalse(mManager.isNeededFor(others))

        getData().setMode(SectionFilterData.MODE_SHOW)

        assertFalse(mManager.isNeededFor(members))
    }

    /**
     * "Members first" or no label at all: still a members' video
     */
    @Test
    fun neededForAnyMembersLabel() {
        val unlabelled = createMembersVideo("members1")
        unlabelled.membersLabel = ""

        assertTrue(mManager.isNeededFor(listOf(createGroup(unlabelled))))
    }

    private fun resolve(): Boolean {
        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }

        return done.size == 1 && done[0]
    }

    private fun read(): Flow<List<String>> {
        mReads.add(mAccount!!)

        val pending = mPendingRead
        if (pending != null) {
            return pending
        }

        if (mIsNetworkDown) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        return TestFlows.just(mMemberships.getValue(mAccount!!))
    }

    private fun getData(): MembersData = MembersDataEntryPoint.from(mContext)

    private fun createGroup(vararg videos: Video): MediaGroup =
        HiddenVideoResolverTest.createGroup(MediaGroup.TYPE_HOME, null, *videos)

    private fun createMembersVideo(videoId: String): Video {
        val video = createVideo(videoId)
        video.membersLabel = "Members only"
        return video
    }

    private fun createVideo(videoId: String): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.author = "Channel"
        return video
    }

    companion object {
        private const val ACCOUNT = "one@example.com"
        private const val OTHER_ACCOUNT = "two@example.com"
        private const val CHANNEL = "UCFLwN7vRu8M057qJF8TsBaA"
        private const val MINUTE_MS = 60 * 1_000L
    }
}
