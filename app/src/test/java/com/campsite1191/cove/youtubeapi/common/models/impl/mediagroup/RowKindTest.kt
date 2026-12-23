package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResultTV
import com.campsite1191.cove.media.youtubeapi.browse.gen.getShelves
import com.campsite1191.cove.media.youtubeapi.next.gen.ShelfRenderer
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.gen.getRowKind
import com.campsite1191.cove.media.youtubeapi.next.gen.getShelves
import com.campsite1191.cove.util.TestHelpers
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The rows of Home that are on every load are found by their tiles and their type, not by their titles, which are translated
 */
@RunWith(RobolectricTestRunner::class)
class RowKindTest {
    @Test
    fun everyLoadRowsHaveTheirKind() {
        val kinds = homeRows(HOME_ROWS).associate { it.title to it.rowKind }

        assertEquals(MediaGroup.ROW_KIND_RECOMMENDED, kinds["Recommended"])
        assertEquals(MediaGroup.ROW_KIND_RECENTLY_UPLOADED, kinds["Recently uploaded"])
        assertEquals(MediaGroup.ROW_KIND_CONTINUE_WATCHING, kinds["Continue watching"])
        assertEquals(MediaGroup.ROW_KIND_WATCH_LATER, kinds["From your Watch later playlist"])
        assertEquals(MediaGroup.ROW_KIND_SHOWS, kinds["Recommended shows"])
        assertEquals(MediaGroup.ROW_KIND_SHORTS, kinds["Shorts"])
        assertEquals(MediaGroup.ROW_KIND_SEARCH_TOPICS, kinds["Explore more topics"])
    }

    /**
     * Rows about a topic or a mix, and Free Primetime shows (movies, not shows)
     */
    @Test
    fun otherRowsHaveNoKind() {
        val kinds = homeRows(HOME_ROWS).associate { it.title to it.rowKind }

        listOf("AI and more", "Start a Music Mix", "New to you", "Listen again", "Free Primetime shows").forEach {
            assertEquals(it, MediaGroup.ROW_KIND_NONE, kinds[it])
        }
    }

    @Test
    fun everyLoadRowsHaveTheirKindInEveryLanguage() {
        val json = TestHelpers.readResource(HOME_ROWS)
            .replace("\"Recently uploaded\"", "\"Neu hochgeladen\"")
            .replace("\"From your Watch later playlist\"", "\"Aus deiner Playlist „Später ansehen“\"")

        val kinds = homeRows(json, isPath = false).associate { it.title to it.rowKind }

        assertEquals(MediaGroup.ROW_KIND_RECENTLY_UPLOADED, kinds["Neu hochgeladen"])
        assertEquals(MediaGroup.ROW_KIND_WATCH_LATER, kinds["Aus deiner Playlist „Später ansehen“"])
    }

    /**
     * The Russian Home of 2025 and the English one: the source of the tiles hasn't changed since
     */
    @Test
    fun recommendedHasItsKindInOlderResponses() {
        assertEquals(MediaGroup.ROW_KIND_RECOMMENDED, homeRows(HOME_RU)[0].rowKind)
        assertEquals(MediaGroup.ROW_KIND_RECOMMENDED, homeRows(HOME_EN)[0].rowKind)
        assertEquals(MediaGroup.ROW_KIND_SHORTS, homeRows(HOME_EN)[1].rowKind)
    }

    @Test
    fun topChannelsHasItsKind() {
        val row = continuationRows(CHANNELS_CONTINUATION).first { it.isChannelRow }

        assertEquals("Top channels you watch", row.title)
        assertEquals(MediaGroup.ROW_KIND_TOP_CHANNELS, row.rowKind)
    }

    /**
     * Recommended starts with an ad, whose slot has no source
     */
    @Test
    fun adsDontCount() {
        val json = APP_JSON.parseToJsonElement(TestHelpers.readResource(HOME_ROWS)).jsonObject
        val contents = rows(json).toMutableList()
        val shows = contents[SHOWS].items().toMutableList()
        shows.add(APP_JSON.parseToJsonElement("{\"adSlotRenderer\": {}}"))
        contents[SHOWS] = contents[SHOWS].jsonObject.withAt(SHELF_ITEMS, JsonArray(shows))
        val updated = json.withAt(SECTION_CONTENTS, JsonArray(contents))

        assertEquals(MediaGroup.ROW_KIND_SHOWS, homeRows(updated.toString(), isPath = false)[SHOWS].rowKind)
        assertEquals("adSlotRenderer", rows(updated)[RECOMMENDED].items()[0].jsonObject.keys.first())
        assertEquals(MediaGroup.ROW_KIND_RECOMMENDED, homeRows(updated.toString(), isPath = false)[RECOMMENDED].rowKind)
    }

    /**
     * A show among the videos (e.g. in Continue watching) doesn't make a row of shows
     */
    @Test
    fun showAmongVideosIsNotARowOfShows() {
        val row = homeRows(HOME_ROWS).first { it.title == "Continue watching" }

        assertEquals(true, row.mediaItems!!.any { it?.isShow == true })
        assertEquals(MediaGroup.ROW_KIND_CONTINUE_WATCHING, row.rowKind)
    }

    @Test
    fun tileWithoutTrackingParamsHasNoKind() {
        val json = TestHelpers.readResource(HOME_ROWS).replace("\"clickTrackingParams\"", "\"otherParams\"")

        assertEquals(MediaGroup.ROW_KIND_NONE, homeRows(json, isPath = false)[RECOMMENDED].rowKind)
    }

    @Test
    fun brokenTrackingParamsHaveNoKind() {
        val json = APP_JSON.parseToJsonElement(TestHelpers.readResource(HOME_ROWS)).jsonObject
        val contents = rows(json).toMutableList()
        contents[RECOMMENDED] = contents[RECOMMENDED].jsonObject.withAt(
            SHELF_ITEMS,
            JsonArray(contents[RECOMMENDED].items().map { it.withBrokenTrackingParams() })
        )
        val updated = json.withAt(SECTION_CONTENTS, JsonArray(contents))

        assertEquals(MediaGroup.ROW_KIND_NONE, homeRows(updated.toString(), isPath = false)[RECOMMENDED].rowKind)
    }

    @Test
    fun emptyShelfHasNoKind() {
        assertEquals(MediaGroup.ROW_KIND_NONE, ShelfRenderer(null, null, null, null, null, null).getRowKind())
    }

    private fun rows(json: JsonObject): JsonArray = json["contents"]!!.jsonObject["tvBrowseRenderer"]!!.jsonObject["content"]!!.jsonObject["tvSurfaceContentRenderer"]!!
        .jsonObject["content"]!!.jsonObject["sectionListRenderer"]!!.jsonObject["contents"]!!.jsonArray

    private fun JsonElement.items(): JsonArray = jsonObject["shelfRenderer"]!!.jsonObject["content"]!!.jsonObject
        .jsonObject["horizontalListRenderer"]!!.jsonObject["items"]!!.jsonArray

    private fun JsonObject.withAt(path: List<String>, value: JsonElement): JsonObject {
        val key = path.first()
        val replaced = if (path.size == 1) value else this[key]!!.jsonObject.withAt(path.drop(1), value)
        return JsonObject(this + (key to replaced))
    }

    private fun JsonElement.withBrokenTrackingParams(): JsonElement {
        if (this !is JsonObject) return this
        val tile = this["tileRenderer"] as? JsonObject ?: return this
        val onSelectCommand = tile["onSelectCommand"] as? JsonObject ?: return this
        return JsonObject(
            this + (
                "tileRenderer" to JsonObject(
                    tile + (
                        "onSelectCommand" to
                            JsonObject(onSelectCommand + ("clickTrackingParams" to JsonPrimitive("%%not base64")))
                        )
                )
                )
        )
    }

    private fun homeRows(path: String) = homeRows(path, isPath = true)

    private fun homeRows(source: String, isPath: Boolean) = APP_JSON.decodeFromString<BrowseResultTV>(if (isPath) TestHelpers.readResource(source) else source).getShelves()!!
        .filterNotNull().map { ShelfSectionMediaGroup(it, MediaGroupOptions.create(MediaGroup.TYPE_HOME)) }

    private fun continuationRows(path: String) = APP_JSON.decodeFromString<WatchNextResultContinuation>(TestHelpers.readResource(path))
        .getShelves()!!.filterNotNull().map { ShelfSectionMediaGroup(it, MediaGroupOptions.create(MediaGroup.TYPE_HOME)) }

    private companion object {
        // Signed in TV responses. The rows of the pages of Home of one load, 4 tiles each, without their menus.
        const val HOME_ROWS = "browse/tv/2026.10.12_home_rows.json"
        const val RECOMMENDED = 0
        const val SHOWS = 6
        const val HOME_EN = "browse/tv/2025.07.30_home.json" // Recommended, Shorts
        const val HOME_RU = "browse/tv/2025.04.06_home.json"
        const val CHANNELS_CONTINUATION = "browse/tv/2025.07.30_home_continuation.json" // Top channels you watch
        val SECTION_CONTENTS = listOf("contents", "tvBrowseRenderer", "content", "tvSurfaceContentRenderer", "content", "sectionListRenderer", "contents")
        val SHELF_ITEMS = listOf("shelfRenderer", "content", "horizontalListRenderer", "items")
    }
}
