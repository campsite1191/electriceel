package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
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
import org.robolectric.shadows.ShadowLooper

/**
 * The subscribed channels of the signed-in account, read before the first cards that need them are shown (see SubscriptionsManager)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SubscriptionsManagerTest {
    private val mContext: Context = RuntimeEnvironment.getApplication()

    // The subscriptions of each account: the name of each channel by its id
    private val mSubscriptions = HashMap<String, Map<String, String?>>()
    private val mReads = ArrayList<String>() // the account of each read
    private lateinit var mManager: SubscriptionsManager
    private var mAccount: String? = ACCOUNT
    private var mIsNetworkDown = false
    private var mPendingRead: TestSubject<Map<String, String?>>? = null // the next reads end when the test says

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        val channels = HashMap<String, String?>()
        channels["UCfexl"] = "Fexl"
        channels["UCfw"] = "Forgotten Weapons"
        channels["UCnoname"] = null
        mSubscriptions[ACCOUNT] = channels
        mSubscriptions[OTHER_ACCOUNT] = Collections.singletonMap("UCother", "Other")
        mManager = SubscriptionsEntryPoint.from(mContext)
        mManager.resetForTesting({ read() }, { mAccount })
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun nothingIsKnownBeforeTheRead() {
        assertFalse(mManager.contains("UCfexl", "Fexl"))
        assertFalse(mManager.contains(null, "Fexl"))
        assertTrue(mManager.getChannelIds("Fexl").isEmpty())
        assertNull(mManager.getName("UCfexl"))
    }

    @Test
    fun channelIsKnownByItsIdOrItsName() {
        assertTrue(resolve())

        assertTrue(mManager.contains("UCfexl", null))
        assertTrue(mManager.contains(null, "Fexl"))
        assertTrue(mManager.contains("UCnoname", "Anything"))
        assertEquals(setOf("UCfw"), HashSet(mManager.getChannelIds("Forgotten Weapons")))
        assertEquals("Forgotten Weapons", mManager.getName("UCfw"))
        assertEquals(listOf(ACCOUNT), mReads)
    }

    /**
     * Another channel of the same name, or the channel after it was renamed: the id tells
     */
    @Test
    fun idWinsOverTheName() {
        resolve()

        assertFalse(mManager.contains("UCimpostor", "Fexl"))
        assertTrue(mManager.contains("UCfexl", "Fexl Renamed"))
        assertFalse(mManager.contains(null, "fexl"))
    }

    @Test
    fun twoChannelsOfOneNameAreBothKnown() {
        val channels = HashMap(mSubscriptions.getValue(ACCOUNT))
        channels["UCfexl2"] = "Fexl"
        mSubscriptions[ACCOUNT] = channels

        resolve()

        assertEquals(HashSet(listOf("UCfexl", "UCfexl2")), HashSet(mManager.getChannelIds("Fexl")))
    }

    @Test
    fun readOnceWhileItsFresh() {
        resolve()
        resolve()
        mManager.setLoadedTimeForTesting(29 * MINUTE_MS)
        resolve()

        assertEquals(1, mReads.size)
    }

    /**
     * An old list is used right away and read again in the background
     */
    @Test
    fun oldListIsReadAgainInTheBackground() {
        resolve()
        mSubscriptions[ACCOUNT] = Collections.singletonMap("UCnew", "New")
        val read = TestSubject<Map<String, String?>>()
        mPendingRead = read
        mManager.setLoadedTimeForTesting(31 * MINUTE_MS)

        assertTrue(resolve())
        assertTrue(mManager.contains(null, "Fexl"))
        assertEquals(2, mReads.size)

        read.onNext(mSubscriptions.getValue(ACCOUNT))
        read.onComplete()

        assertFalse(mManager.contains(null, "Fexl"))
        assertTrue(mManager.contains(null, "New"))
    }

    /**
     * The cards are shown, the list is read again a minute later
     */
    @Test
    fun failedReadIsRetriedAfterAMinute() {
        mIsNetworkDown = true

        assertTrue(resolve())
        assertTrue(resolve())
        assertEquals(1, mReads.size)

        mIsNetworkDown = false
        mManager.setFailedTimeForTesting(MINUTE_MS + 1)

        assertTrue(resolve())
        assertEquals(2, mReads.size)
        assertTrue(mManager.contains(null, "Fexl"))
    }

    /**
     * A failed read keeps the list known before
     */
    @Test
    fun failedRefreshKeepsTheList() {
        resolve()
        mIsNetworkDown = true
        mManager.setLoadedTimeForTesting(31 * MINUTE_MS)

        resolve()

        assertEquals(2, mReads.size)
        assertTrue(mManager.contains(null, "Fexl"))
    }

    @Test
    fun eachAccountHasItsOwnList() {
        resolve()
        mAccount = OTHER_ACCOUNT

        assertFalse(mManager.contains(null, "Fexl"))

        resolve()

        assertTrue(mManager.contains(null, "Other"))
        assertFalse(mManager.contains("UCfexl", null))
        assertEquals(listOf(ACCOUNT, OTHER_ACCOUNT), mReads)
    }

    @Test
    fun signedOutNothingIsRead() {
        mAccount = null

        assertTrue(resolve())
        assertTrue(mReads.isEmpty())
        assertFalse(mManager.contains(null, "Fexl"))
    }

    /**
     * The list read for an account left meanwhile isn't the one picked now's
     */
    @Test
    fun readOfAnAccountLeftMeanwhileIsDropped() {
        val read = TestSubject<Map<String, String?>>()
        mPendingRead = read
        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }

        mAccount = OTHER_ACCOUNT
        read.onNext(mSubscriptions.getValue(ACCOUNT))
        read.onComplete()

        assertEquals(listOf(true), done)
        assertFalse(mManager.contains(null, "Fexl"))
    }

    /**
     * Groups that wait at once share one read
     */
    @Test
    fun groupsWaitingAtOnceShareTheRead() {
        val read = TestSubject<Map<String, String?>>()
        mPendingRead = read
        val done = ArrayList<Boolean>()

        TestFlows.subscribe(mManager.resolve()) { done.add(it) }
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }

        assertTrue(done.isEmpty())

        read.onNext(mSubscriptions.getValue(ACCOUNT))
        read.onComplete()

        assertEquals(listOf(true, true), done)
        assertEquals(1, mReads.size)
    }

    @Test
    fun subscribingInTheAppCountsRightAway() {
        resolve()

        mManager.onSubscriptionChanged("UCnew", "New", true)
        mManager.onSubscriptionChanged("UCfexl", null, false)

        assertTrue(mManager.contains(null, "New"))
        assertTrue(mManager.contains("UCnew", null))
        assertFalse(mManager.contains(null, "Fexl"))
        assertFalse(mManager.contains("UCfexl", null))
        assertEquals(1, mReads.size)
    }

    /**
     * The card of a collaboration names it "X and Y": that's no channel's name. The id still counts.
     */
    @Test
    fun collaborationNameIsNotTakenAsTheChannels() {
        resolve()

        mManager.onSubscriptionChanged("UCjc", "Forgotten Weapons and Jackson Crawford", true)

        assertTrue(mManager.contains("UCjc", null))
        assertTrue(mManager.getChannelIds("Forgotten Weapons and Jackson Crawford").isEmpty())
        assertNull(mManager.getName("UCjc"))
    }

    /**
     * Renamed: the card has the name it has now
     */
    @Test
    fun subscribingAgainTakesTheNameOfNow() {
        resolve()

        mManager.onSubscriptionChanged("UCfexl", "Fexl Science", true)

        assertTrue(mManager.contains(null, "Fexl Science"))
        assertFalse(mManager.contains(null, "Fexl"))
    }

    /**
     * Nothing known yet: the read tells
     */
    @Test
    fun subscribingBeforeTheReadChangesNothing() {
        mManager.onSubscriptionChanged("UCnew", "New", true)

        assertFalse(mManager.contains("UCnew", null))
    }

    /**
     * Kept on disk: a start uses it at once, the channels without a name too
     */
    @Test
    fun listSurvivesRestart() {
        resolve()
        mManager.onSubscriptionChanged("UCnew", "Two\nLines", true)

        mManager.restoreForTesting()
        ShadowLooper.shadowMainLooper().idle() // the restore is posted to the main thread

        assertTrue(mManager.contains(null, "Fexl"))
        assertTrue(mManager.contains("UCnoname", null))
        assertTrue(mManager.contains("UCnew", null))
        assertTrue(mManager.getChannelIds("Two\nLines").isEmpty())
        assertTrue(resolve())
        assertEquals(1, mReads.size)
    }

    private fun resolve(): Boolean {
        val done = ArrayList<Boolean>()
        TestFlows.subscribe(mManager.resolve()) { done.add(it) }

        return done.size == 1 && done[0]
    }

    private fun read(): Flow<Map<String, String?>> {
        mReads.add(mAccount!!)

        val pending = mPendingRead
        if (pending != null) {
            return pending
        }

        if (mIsNetworkDown) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        return TestFlows.just(mSubscriptions.getValue(mAccount!!))
    }

    companion object {
        private const val ACCOUNT = "one@example.com"
        private const val OTHER_ACCOUNT = "two@example.com"
        private const val MINUTE_MS = 60 * 1_000L
    }
}
