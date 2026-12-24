package com.campsite1191.cove.config.prefs

import android.util.Pair
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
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
 * A channel is matched by its channel id, by its name only when the card or the entry has none (yuliskov/SmartTube#6311)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class BlockedChannelDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefs.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefs.onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun otherChannelOfTheSameNameIsNotBlocked() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")

        assertTrue(data.containsChannel(NEWS_ID, "News"))
        assertFalse(data.containsChannel(OTHER_NEWS_ID, "News"))
        assertFalse(data.containsChannel(OTHER_NEWS_ID, "news"))
    }

    @Test
    fun renamedChannelIsStillBlocked() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")

        assertTrue(data.containsChannel(NEWS_ID, "News Daily"))
    }

    /**
     * Most cards of Home have no id
     */
    @Test
    fun cardWithoutIdIsMatchedByName() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")

        assertTrue(data.containsChannel(null, "News"))
        assertTrue(data.containsChannel(null, "NEWS"))
        assertFalse(data.containsChannel(null, "News Daily"))
    }

    /**
     * Blocked from a card without the id: the name is all there is to match
     */
    @Test
    fun channelBlockedWithoutIdIsMatchedByName() {
        val data = getData()

        data.addChannel(null, "News")

        assertTrue(data.containsChannel(NEWS_ID, "News"))
        assertTrue(data.containsChannel(null, "news"))
        assertFalse(data.containsChannel(NEWS_ID, "News Daily"))
    }

    /**
     * A card of a playlist has its page's id ("VL..."), not its channel's: the name tells
     */
    @Test
    fun playlistOfBlockedChannelIsBlocked() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")

        assertTrue(data.containsChannel(NEWS_PLAYLIST_ID, "News"))
        assertFalse(data.containsChannel(NEWS_PLAYLIST_ID, "News Daily"))
    }

    @Test
    fun channelBlockedFromPlaylistIsMatchedByName() {
        val data = getData()

        data.addChannel(NEWS_PLAYLIST_ID, "News")

        assertTrue(data.containsChannel(NEWS_ID, "News"))
        assertFalse(data.containsChannel(NEWS_ID, "News Daily"))
    }

    @Test
    fun twoChannelsOfTheSameNameAreBothBlocked() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")
        data.addChannel(OTHER_NEWS_ID, "News")

        assertEquals(2, data.getChannelCount())
        assertTrue(data.containsChannel(NEWS_ID, "News"))
        assertTrue(data.containsChannel(OTHER_NEWS_ID, "News"))
    }

    @Test
    fun unblockingOneOfTwoChannelsOfTheSameNameKeepsTheOther() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")
        data.addChannel(OTHER_NEWS_ID, "News")
        data.removeChannel(OTHER_NEWS_ID, "News")

        assertTrue(data.containsChannel(NEWS_ID, "News"))
        assertFalse(data.containsChannel(OTHER_NEWS_ID, "News"))
    }

    @Test
    fun blockingARenamedChannelAgainReplacesItsEntry() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")
        data.addChannel(NEWS_ID, "News Daily")

        assertEquals(listOf(Pair(NEWS_ID, "News Daily")), data.getChannelIdsWithNames())
    }

    /**
     * Unblock of a video of the channel after it's renamed
     */
    @Test
    fun renamedChannelIsUnblocked() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")
        data.removeChannel(NEWS_ID, "News Daily")

        assertTrue(data.isEmpty)
    }

    @Test
    fun channelsAreSortedByName() {
        val data = getData()

        data.addChannel("UCbeta", "beta")
        data.addChannel(OTHER_NEWS_ID, "News")
        data.addChannel("UCalpha", "Alpha")
        data.addChannel(NEWS_ID, "News")

        assertEquals(listOf("Alpha", "beta", "News", "News"), names(data))
        assertEquals(NEWS_ID, data.getChannelIdsWithNames()[2].first)
    }

    @Test
    fun channelsSurviveRestart() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")
        data.addChannel(OTHER_NEWS_ID, "News")
        data.addChannel(null, "Gaming")
        data.persistPendingData()
        // Reads the saved values again: what the next start does
        data.onProfileChanged()

        val restored = getData()

        assertEquals(3, restored.getChannelCount())
        assertTrue(restored.containsChannel(OTHER_NEWS_ID, "News"))
        assertFalse(restored.containsChannel("UCcccccccccccccccccccccc", "News"))
        assertTrue(restored.containsChannel("UCcccccccccccccccccccccc", "Gaming"))
    }

    /**
     * The list of the very old versions (id -> name) adds only the channels that aren't blocked already
     */
    @Test
    fun oldListAddsOnlyTheChannelsNotBlocked() {
        val channels = listOf(Helpers.mergeObj(NEWS_ID, "News Daily"))
        prefs.setProfileData(
            BlockedChannelData.BLOCKED_CHANNEL_DATA,
            Helpers.mergeData(channels, mapOf(NEWS_ID to "News"))
        )
        getData().onProfileChanged()

        assertEquals(listOf(Pair(NEWS_ID, "News Daily")), getData().getChannelIdsWithNames())

        prefs.setProfileData(
            BlockedChannelData.BLOCKED_CHANNEL_DATA,
            Helpers.mergeData(channels, mapOf(OTHER_NEWS_ID to "News"))
        )
        getData().onProfileChanged()

        assertEquals(2, getData().getChannelCount())
    }

    /**
     * Blocked from a card of Home, then its video's channel is found
     */
    @Test
    fun channelBlockedByNameGetsItsId() {
        val data = getData()

        data.addChannel(null, "News")
        data.setChannelId("News", NEWS_ID)

        assertEquals(listOf(Pair(NEWS_ID, "News")), data.getChannelIdsWithNames())
        assertFalse(data.containsChannel(OTHER_NEWS_ID, "News"))
    }

    @Test
    fun unblockedChannelDoesNotGetItsId() {
        val data = getData()

        data.addChannel(null, "News")
        data.removeChannel(null, "News")
        data.setChannelId("News", NEWS_ID)

        assertTrue(data.isEmpty)
    }

    @Test
    fun channelBlockedWithIdKeepsIt() {
        val data = getData()

        data.addChannel(OTHER_NEWS_ID, "News")
        data.setChannelId("News", NEWS_ID)

        assertEquals(listOf(Pair(OTHER_NEWS_ID, "News")), data.getChannelIdsWithNames())
    }

    /**
     * Only a channel blocked with its id might be another channel than the card's of the same name
     */
    @Test
    fun cardMightBeOfChannelBlockedWithId() {
        val data = getData()

        data.addChannel(NEWS_ID, "News")
        data.addChannel(null, "Gaming")
        data.addChannel(NEWS_PLAYLIST_ID, "Music")

        assertTrue(data.mayContainChannel(null, "news"))
        assertTrue(data.mayContainChannel(NEWS_ID, "News Daily"))
        assertFalse(data.mayContainChannel(OTHER_NEWS_ID, "News Daily"))
        assertFalse(data.mayContainChannel(null, "Gaming"))
        assertFalse(data.mayContainChannel(null, "Music"))
    }

    @Test
    fun channelIdsAreTheChannelsNotThePlaylists() {
        val data = getData()

        data.addChannel(null, "Gaming")
        data.addChannel(NEWS_PLAYLIST_ID, "Music")

        assertFalse(data.hasChannelIds())

        data.addChannel(NEWS_ID, "News")

        assertTrue(data.hasChannelIds())
    }

    private fun names(data: BlockedChannelData): List<String?> {
        val result = ArrayList<String?>()

        for (channel in data.getChannelIdsWithNames()) {
            result.add(channel.second)
        }

        return result
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefs, BlockedChannelData.BLOCKED_CHANNEL_DATA)
        getData().onProfileChanged()
    }

    private val prefs: AppPrefs
        get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): BlockedChannelData = BlockedChannelDataEntryPoint.from(RuntimeEnvironment.getApplication())

    companion object {
        private const val NEWS_ID = "UCaaaaaaaaaaaaaaaaaaaaaa"
        private const val OTHER_NEWS_ID = "UCbbbbbbbbbbbbbbbbbbbbbb"
        private const val NEWS_PLAYLIST_ID = "VLPLaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    }
}
