package com.campsite1191.cove.config.prefs

import android.util.Pair
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.FilterExclusionDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FilterExclusionDataTest {
    companion object {
        private const val DATA_KEY = "filter_exclusion_data"
        private val STREAMED = FilterExclusionData.FILTER_STREAMED
        private val WATCH_LATER = FilterExclusionData.FILTER_WATCH_LATER
        private val COLLABORATIONS = FilterExclusionData.FILTER_COLLABORATIONS
    }

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun nothingIsExcludedByDefault() {
        val data = getData()

        assertFalse(data.isExcluded(STREAMED, "UCclimbing", "World Climbing"))
        assertTrue(data.getChannels(STREAMED).isEmpty())
    }

    @Test
    fun channelIsExcludedOnlyFromThePickedFilters() {
        val data = getData()

        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)

        assertTrue(data.isExcluded(STREAMED, "UCclimbing", "World Climbing"))
        assertFalse(data.isExcluded(WATCH_LATER, "UCclimbing", "World Climbing"))
        assertFalse(data.isExcluded(COLLABORATIONS, "UCclimbing", "World Climbing"))
        assertFalse(data.isExcluded(STREAMED, "UCother", "Other"))
    }

    /**
     * Most TV cards have only the channel name
     */
    @Test
    fun channelIsFoundByItsNameWhenTheCardHasNoId() {
        val data = getData()

        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)

        assertTrue(data.isExcluded(STREAMED, null, "World Climbing"))
        assertFalse(data.isExcluded(STREAMED, null, "world climbing"))
    }

    /**
     * Another channel of the same name, or the channel after it was renamed
     */
    @Test
    fun idWinsOverTheName() {
        val data = getData()

        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)

        assertFalse(data.isExcluded(STREAMED, "UCimpostor", "World Climbing"))
        assertTrue(data.isExcluded(STREAMED, "UCclimbing", "IFSC"))
    }

    /**
     * Excluded from a card without the id, it's found by the id once a card with it is excluded too
     */
    @Test
    fun idIsAddedLater() {
        val data = getData()

        data.setExcluded(STREAMED, null, "World Climbing", true)
        data.setExcluded(WATCH_LATER, "UCclimbing", "World Climbing", true)

        assertTrue(data.isExcluded(STREAMED, "UCclimbing", "IFSC"))
        assertEquals(listOf("UCclimbing"), getIds(data.getChannels(STREAMED)))
    }

    @Test
    fun channelIsIncludedAgain() {
        val data = getData()

        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)
        data.setExcluded(WATCH_LATER, "UCclimbing", "World Climbing", true)
        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", false)

        assertFalse(data.isExcluded(STREAMED, "UCclimbing", "World Climbing"))
        assertTrue(data.isExcluded(WATCH_LATER, "UCclimbing", "World Climbing"))
        assertTrue(data.getChannels(STREAMED).isEmpty())

        data.setExcluded(WATCH_LATER, null, "World Climbing", false)

        assertTrue(data.getChannels(WATCH_LATER).isEmpty())
    }

    @Test
    fun channelsOfAFilterAreByName() {
        val data = getData()

        data.setExcluded(STREAMED, "UCifsc", "World Climbing", true)
        data.setExcluded(STREAMED, "UCbouldering", "bouldering league", true)
        data.setExcluded(WATCH_LATER, "UCcooking", "Cooking", true)
        data.setExcluded(STREAMED, "UCalpine", null, true)

        assertEquals(listOf("bouldering league", "UCalpine", "World Climbing"), getTitles(data.getChannels(STREAMED)))
        assertEquals(listOf("Cooking"), getTitles(data.getChannels(WATCH_LATER)))
    }

    @Test
    fun exclusionsSurviveRestart() {
        val data = getData()

        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)
        data.setExcluded(COLLABORATIONS, null, "Sidemen", true)
        restart()

        val restored = getData()

        assertTrue(restored.isExcluded(STREAMED, null, "World Climbing"))
        assertTrue(restored.isExcluded(COLLABORATIONS, "UCsidemen", "Sidemen"))
        assertFalse(restored.isExcluded(STREAMED, null, "Sidemen"))
    }

    @Test
    fun includingTheLastChannelIsSaved() {
        val data = getData()

        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)
        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", false)
        restart()

        assertTrue(getData().getChannels(STREAMED).isEmpty())
    }

    @Test
    fun eachAccountHasItsOwnChannels() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.setExcluded(STREAMED, "UCclimbing", "World Climbing", true)

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts with none, not the other account's
        assertFalse(data.isExcluded(STREAMED, "UCclimbing", "World Climbing"))

        data.setExcluded(STREAMED, "UCcooking", "Cooking", true)

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(data.isExcluded(STREAMED, "UCclimbing", "World Climbing"))
        assertFalse(data.isExcluded(STREAMED, "UCcooking", "Cooking"))

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(listOf("Cooking"), getTitles(data.getChannels(STREAMED)))
    }

    private fun getTitles(channels: List<Pair<String?, String?>>): List<String?> {
        val titles = ArrayList<String?>()

        for (channel in channels) {
            titles.add(channel.second ?: channel.first)
        }

        return titles
    }

    private fun getIds(channels: List<Pair<String?, String?>>): List<String?> {
        val ids = ArrayList<String?>()

        for (channel in channels) {
            ids.add(channel.first)
        }

        return ids
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), DATA_KEY)
        restart()
    }

    /**
     * Reads the saved values again: what the next start does
     */
    private fun restart() {
        getPrefs().onAccountChanged(null)
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): FilterExclusionData = FilterExclusionDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
