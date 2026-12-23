package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.BrowseResultTV
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.getShelves
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getType
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.ShelfRenderer
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.getItemWrappers
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.getShelves
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.isChannelRow
import com.campsite1191.cove.util.TestHelpers
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A row of channels (e.g. "Top channels you watch") is found by its items, not by its title, which is translated
 */
@RunWith(RobolectricTestRunner::class)
class ChannelRowTest {
    @Test
    fun topChannelsYouWatchIsAChannelRow() {
        val row = continuationRows(TestHelpers.readResource(HOME_CONTINUATION))[TOP_CHANNELS]

        assertEquals("Top channels you watch", row.title)
        assertTrue(row.isChannelRow)
    }

    @Test
    fun topChannelsYouWatchIsAChannelRowInEveryLanguage() {
        val json = TestHelpers.readResource(HOME_CONTINUATION).replace("Top channels you watch", "Kanäle, die du dir oft ansiehst")

        assertTrue(continuationRows(json)[TOP_CHANNELS].isChannelRow)
    }

    /**
     * The rows of videos, Recommended and Shorts, in English and in Russian
     */
    @Test
    fun videoRowsAreNotChannelRows() {
        val rows = continuationRows(TestHelpers.readResource(HOME_CONTINUATION)).filterIndexed { index, _ -> index != TOP_CHANNELS } +
                homeRows(HOME_EN) + homeRows(HOME_RU)

        assertTrue(rows.size > 5)
        rows.forEach { assertFalse(it.title, it.isChannelRow) }
    }

    /**
     * "Top live games" of Gaming: its games are channels too, shown with box art rather than an avatar
     */
    @Test
    fun topLiveGamesIsNotAChannelRow() {
        val rows = homeRows(GAMING)
        val games = rows.first { it.title == "Top live games" }

        assertTrue(games.mediaItems!!.all { it?.type == MediaItem.TYPE_CHANNEL })
        rows.forEach { assertFalse(it.title, it.isChannelRow) }
    }

    /**
     * The rows of the player, e.g. "Uploads for channel: Digital Foundry": the channel, then its videos
     */
    @Test
    fun pivotShelfWithAChannelIsNotAChannelRow() {
        val shelves = findShelves(TestHelpers.readResource(PIVOT)).filter { it.tvhtml5ShelfRendererType == PIVOT_TYPE }

        assertTrue(shelves.any { it.getItemWrappers()?.any { it?.getType() == MediaItem.TYPE_CHANNEL } == true })
        shelves.forEach { assertFalse(it.isChannelRow()) }
    }

    @Test
    fun emptyShelfIsNotAChannelRow() {
        assertFalse(ShelfRenderer(null, null, null, null, null, null).isChannelRow())
    }

    private fun continuationRows(json: String) = APP_JSON.decodeFromString<WatchNextResultContinuation>(json).getShelves()!!
        .filterNotNull().map { ShelfSectionMediaGroup(it, MediaGroupOptions.create(MediaGroup.TYPE_HOME)) }

    private fun homeRows(path: String) = APP_JSON.decodeFromString<BrowseResultTV>(TestHelpers.readResource(path)).getShelves()!!
        .filterNotNull().map { ShelfSectionMediaGroup(it, MediaGroupOptions.create(MediaGroup.TYPE_HOME)) }

    private fun findShelves(json: String): List<ShelfRenderer> {
        val result = mutableListOf<ShelfRenderer>()
        collectShelves(APP_JSON.parseToJsonElement(json), result)
        return result
    }

    private fun collectShelves(element: JsonElement, result: MutableList<ShelfRenderer>) {
        when (element) {
            is JsonObject -> {
                element["shelfRenderer"]?.let { result.add(APP_JSON.decodeFromJsonElement<ShelfRenderer>(it)) }
                element.values.forEach { collectShelves(it, result) }
            }
            is JsonArray -> element.forEach { collectShelves(it, result) }
            else -> Unit
        }
    }

    private companion object {
        // Signed in TV responses
        const val HOME_CONTINUATION = "browse/tv/2025.07.30_home_continuation.json"
        const val TOP_CHANNELS = 2 // 7 round channel tiles
        const val HOME_EN = "browse/tv/2025.07.30_home.json" // Recommended, Shorts
        const val HOME_RU = "browse/tv/2025.04.06_home.json"

        // Signed out, 2 items per row
        const val GAMING = "browse/tv/2026.10.04_gaming.json"
        const val PIVOT = "next/v2/next_2023.11.25.json"
        const val PIVOT_TYPE = "TVHTML5_SHELF_RENDERER_TYPE_PIVOT"
    }
}
