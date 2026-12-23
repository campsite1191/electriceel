package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GeneralDataEntryPoint

import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import java.util.function.Function

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

/**
 * The last playlist, the playlists' sort orders and the remembered positions follow the ids the groups and the playlists kept on
 * the device have now (see GroupReferences)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class GeneralDataGroupIdsTest {
    @Before
    fun setUp() {
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun playlistReferencesTakeTheNewIds() {
        val data = getData()
        data.setLastPlaylistId(OLD_ID)
        data.setPlaylistOrder(OLD_ID, 2)
        data.setPlaylistOrder("PLyoutubeplaylist", 1)
        data.setSelectedItem(10, playlistCard(OLD_ID))
        data.setSelectedItem(20, videoCard("video1"))

        val ids = mapOf(OLD_ID to NEW_ID)
        data.normalizeGroupIds(nullableResult { null }, nullableResult { id -> ids[id] }, mapOf(20 to 21))

        repeat(2) {
            assertEquals(NEW_ID, data.getLastPlaylistId())
            assertEquals(2, data.getPlaylistOrder(NEW_ID))
            assertEquals(-1, data.getPlaylistOrder(OLD_ID))
            assertEquals(1, data.getPlaylistOrder("PLyoutubeplaylist"))
            assertEquals(NEW_ID, data.getSelectedItem(10)!!.playlistId)
            assertEquals(NEW_ID, data.getSelectedItem(10)!!.channelId)
            assertNull(data.getSelectedItem(20))
            assertEquals("video1", data.getSelectedItem(21)!!.videoId)

            data.persistPendingData()
            data.onProfileChanged() // read again
        }
    }

    /**
     * Set after the change on this device, the new id's order is the newer
     */
    @Test
    fun newIdsOrderIsKept() {
        val data = getData()
        data.setPlaylistOrder(OLD_ID, 2)
        data.setPlaylistOrder(NEW_ID, 3)

        data.normalizeGroupIds(nullableResult { null }, nullableResult { id -> if (OLD_ID == id) NEW_ID else null }, emptyMap())

        assertEquals(3, data.getPlaylistOrder(NEW_ID))
        assertEquals(-1, data.getPlaylistOrder(OLD_ID))
    }

    private fun playlistCard(playlistId: String): Video {
        val item = Video()
        item.playlistId = playlistId
        item.channelId = playlistId
        item.title = "Climbing"
        return item
    }

    private fun videoCard(videoId: String): Video {
        val item = Video()
        item.videoId = videoId
        return item
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), GeneralData.GENERAL_DATA)
        getData().onProfileChanged()
    }

    private fun getPrefs(): AppPrefs =
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): GeneralData =
        GeneralDataEntryPoint.from(RuntimeEnvironment.getApplication())

    /**
     * A null id means unchanged, but Kotlin sees the Java interface's types as non-null
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T, R> nullableResult(block: (T) -> R?): Function<T, R> =
        Function<T, R?> { block(it) } as Function<T, R>

    private companion object {
        const val OLD_ID = "Ab12Cd34Ef56"
        const val NEW_ID = "p-3333333333333333"
    }
}
