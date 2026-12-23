package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.di.ChildModeEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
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

/**
 * Child mode keeps to the subscribed channels (#6310)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ChildModeManagerTest {
    // What each account is subscribed to
    private val mSubscriptions: MutableMap<String?, List<String>> = HashMap()
    private val mLoads = ArrayList<String?>() // the account of each load
    private lateinit var mContext: Context
    private lateinit var mManager: ChildModeManager
    private lateinit var mGeneralData: GeneralData
    private var mAccount: String? = ACCOUNT
    private var mIsNetworkDown = false

    @Before
    fun setUp() {
        mContext = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        mGeneralData = GeneralDataEntryPoint.from(mContext)
        mGeneralData.setChildModeEnabled(true)
        mSubscriptions[ACCOUNT] = listOf(SUBSCRIBED)
        mSubscriptions[OTHER_ACCOUNT] = listOf(NOT_SUBSCRIBED)
        mManager = ChildModeEntryPoint.from(mContext)
        mManager.resetForTesting({ load() }, { mAccount })
    }

    @After
    fun tearDown() {
        mGeneralData.setChildModeEnabled(false)
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun everyChannelOpensWithoutChildMode() {
        mGeneralData.setChildModeEnabled(false)

        assertTrue(opens(NOT_SUBSCRIBED))
        assertFalse(mManager.isHidden(NOT_SUBSCRIBED))
        assertTrue(mLoads.isEmpty())
    }

    @Test
    fun onlySubscribedChannelsOpen() {
        assertTrue(opens(SUBSCRIBED))
        assertFalse(opens(NOT_SUBSCRIBED))

        assertFalse(mManager.isHidden(SUBSCRIBED))
        assertTrue(mManager.isHidden(NOT_SUBSCRIBED))
    }

    /**
     * A handle from a link can't be told to be one of them
     */
    @Test
    fun handleDoesNotOpen() {
        assertFalse(opens("@subscribed"))
    }

    @Test
    fun playlistOpenedAsChannelIsNotChecked() {
        assertTrue(opens("VLPLplaylist"))
        assertTrue(opens(null))
        assertTrue(mLoads.isEmpty())
    }

    @Test
    fun subscriptionsAreReadAgainOnceOld() {
        assertTrue(opens(SUBSCRIBED))
        assertTrue(opens(SUBSCRIBED))
        assertEquals(1, mLoads.size)

        mManager.setLoadedTimeForTesting(5 * MINUTE_MS)

        assertTrue(opens(SUBSCRIBED))
        assertEquals(2, mLoads.size)
    }

    /**
     * It might have just been subscribed to (e.g. on the phone), but a channel tried again and again isn't read every time
     */
    @Test
    fun channelSubscribedToMeanwhileOpensAfterRetryPeriod() {
        assertFalse(opens(NOT_SUBSCRIBED))
        mSubscriptions[ACCOUNT] = listOf(SUBSCRIBED, NOT_SUBSCRIBED)

        assertFalse(opens(NOT_SUBSCRIBED))
        assertEquals(1, mLoads.size)

        mManager.setLoadedTimeForTesting(MINUTE_MS / 2)

        assertTrue(opens(NOT_SUBSCRIBED))
        assertEquals(2, mLoads.size)
    }

    @Test
    fun channelUnsubscribedFromMeanwhileDoesNotOpenOnceOld() {
        assertTrue(opens(SUBSCRIBED))
        mSubscriptions[ACCOUNT] = emptyList()
        mManager.setLoadedTimeForTesting(5 * MINUTE_MS)

        assertFalse(opens(SUBSCRIBED))
    }

    @Test
    fun nothingOpensWhenSubscriptionsCantBeRead() {
        mIsNetworkDown = true

        assertFalse(opens(SUBSCRIBED))
        assertTrue(mManager.isHidden(SUBSCRIBED))
    }

    @Test
    fun knownSubscriptionsStayWhenTheyCantBeReadAgain() {
        assertTrue(opens(SUBSCRIBED))
        mIsNetworkDown = true
        mManager.setLoadedTimeForTesting(5 * MINUTE_MS)

        assertTrue(opens(SUBSCRIBED))
        assertFalse(opens(NOT_SUBSCRIBED))
        assertEquals(3, mLoads.size)
    }

    @Test
    fun subscriptionsAreTheSelectedAccounts() {
        assertTrue(opens(SUBSCRIBED))
        mAccount = OTHER_ACCOUNT

        assertTrue(mManager.isHidden(NOT_SUBSCRIBED))
        assertTrue(opens(NOT_SUBSCRIBED))
        assertFalse(opens(SUBSCRIBED))
        assertEquals(listOf(ACCOUNT, OTHER_ACCOUNT), mLoads)
    }

    @Test
    fun signedOutUsesTheChannelsOnTheDevice() {
        mAccount = null
        mSubscriptions[null] = listOf(SUBSCRIBED)

        assertTrue(opens(SUBSCRIBED))
        assertFalse(opens(NOT_SUBSCRIBED))
    }

    @Test
    fun unsubscribedChannelCardsAreHiddenOnChannelPage() {
        assertTrue(opens(SUBSCRIBED))

        val channelPage = createGroup(MediaGroup.TYPE_CHANNEL)
        channelPage.add(createChannel(SUBSCRIBED))
        channelPage.add(createChannel(NOT_SUBSCRIBED))
        channelPage.add(createVideo())

        assertEquals(2, channelPage.getSize())
        assertEquals(SUBSCRIBED, channelPage.get(0)!!.channelId)
        assertEquals("video1", channelPage.get(1)!!.videoId)
    }

    /**
     * The channel cards of a featured channels shelf only: the rest of the page stays as it is
     */
    @Test
    fun featuredChannelsRowIsEmptied() {
        val featured = createGroup(MediaGroup.TYPE_CHANNEL)
        featured.add(createChannel(NOT_SUBSCRIBED))
        featured.add(createChannel("UCother"))

        assertTrue(featured.isEmpty())
    }

    @Test
    fun channelCardsStayInOtherSections() {
        val channels = createGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)
        channels.add(createChannel(NOT_SUBSCRIBED))

        assertEquals(1, channels.getSize())
    }

    @Test
    fun channelCardsStayWithoutChildMode() {
        mGeneralData.setChildModeEnabled(false)

        val channelPage = createGroup(MediaGroup.TYPE_CHANNEL)
        channelPage.add(createChannel(NOT_SUBSCRIBED))

        assertEquals(1, channelPage.getSize())
    }

    @Test
    fun playlistCardsStayOnChannelPage() {
        val playlist = Video()
        playlist.itemType = MediaItem.TYPE_PLAYLIST
        playlist.playlistId = "PLplaylist"
        playlist.channelId = NOT_SUBSCRIBED
        playlist.title = "Playlist"

        val channelPage = createGroup(MediaGroup.TYPE_CHANNEL)
        channelPage.add(playlist)

        assertEquals(1, channelPage.getSize())
    }

    private fun load(): Flow<List<String>> {
        mLoads.add(mAccount)

        if (mIsNetworkDown) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        return TestFlows.just(mSubscriptions.getValue(mAccount))
    }

    /**
     * @return the channel opened (the loads end at once here)
     */
    private fun opens(channelId: String?): Boolean {
        val isOpened = booleanArrayOf(false)
        mManager.checkChannel(mContext, channelId) { isOpened[0] = true }
        return isOpened[0]
    }

    private fun createGroup(type: Int): VideoGroup =
        VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_ROW, 0))

    /**
     * Like the tiles of a featured channels shelf: a channel id, no video id
     */
    private fun createChannel(channelId: String): Video {
        val video = Video()
        video.itemType = MediaItem.TYPE_CHANNEL
        video.channelId = channelId
        video.title = "Channel $channelId"
        return video
    }

    private fun createVideo(): Video {
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "video1"
        video.channelId = NOT_SUBSCRIBED
        video.title = "Video"
        video.author = "Channel"
        video.secondTitle = "Channel • 5K views • 3 weeks ago"
        return video
    }

    private companion object {
        private const val ACCOUNT = "one@example.com"
        private const val OTHER_ACCOUNT = "two@example.com"
        private const val SUBSCRIBED = "UCsubscribed"
        private const val NOT_SUBSCRIBED = "UCnotsubscribed"
        private const val MINUTE_MS = 60 * 1_000L
    }
}
