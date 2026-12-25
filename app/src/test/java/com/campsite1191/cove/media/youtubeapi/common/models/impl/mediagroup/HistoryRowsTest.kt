package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.gen.Shelf
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.TestHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * History is split into two rows by kind, like My videos: its videos, then its shorts (issue #22). Its shorts aren't hidden.
 */
@RunWith(RobolectricTestRunner::class)
class HistoryRowsTest {
    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
    }

    @After
    fun tearDown() {
        MediaServiceData.instance.updateContentHidden(MediaServiceData.CONTENT_SHORTS_ALL or MediaServiceData.CONTENT_SHORTS_HISTORY, false)
    }

    @Test
    fun videosRowHasTheVideosOnly() {
        val row = history(FeedPart.VIDEOS)

        assertEquals(listOf(VIDEO_ID), row.mediaItems!!.map { it?.videoId })
        // The app titles the row of shorts by its kind
        assertNotEquals(MediaGroup.ROW_KIND_SHORTS, row.rowKind)
    }

    @Test
    fun shortsRowHasTheShortsOnly() {
        val row = history(FeedPart.SHORTS)

        assertEquals(listOf(LANDSCAPE_SHORT_ID, PORTRAIT_SHORT_ID), row.mediaItems!!.map { it?.videoId })
        assertEquals(listOf(true, true), row.mediaItems!!.map { it?.isShorts })
        assertEquals(MediaGroup.ROW_KIND_SHORTS, row.rowKind)
    }

    /**
     * The items of the other row aren't hidden by Hide content: the app doesn't count them as lost to it
     */
    @Test
    fun otherRowsItemsArentCounted() {
        assertEquals(0, history(FeedPart.VIDEOS).filteredVideoCount)
        assertEquals(0, history(FeedPart.SHORTS).filteredVideoCount)
    }

    /**
     * The option saved before (on by default) and Hide shorts everywhere don't hide the shorts of History
     */
    @Test
    fun shortsArentHiddenFromHistory() {
        MediaServiceData.instance.updateContentHidden(MediaServiceData.CONTENT_SHORTS_ALL or MediaServiceData.CONTENT_SHORTS_HISTORY, true)

        assertEquals(listOf(VIDEO_ID, LANDSCAPE_SHORT_ID, PORTRAIT_SHORT_ID), history(FeedPart.ALL).mediaItems!!.map { it?.videoId })
        assertEquals(listOf(LANDSCAPE_SHORT_ID, PORTRAIT_SHORT_ID), history(FeedPart.SHORTS).mediaItems!!.map { it?.videoId })
    }

    /**
     * Its next pages are read with the options of the row (see BrowseService.continueGroupTV)
     */
    @Test
    fun rowKeepsItsPart() {
        assertEquals(FeedPart.VIDEOS, history(FeedPart.VIDEOS).part)
        assertEquals(FeedPart.SHORTS, history(FeedPart.SHORTS).part)
        assertEquals(FeedPart.ALL, history(FeedPart.ALL).part)
    }

    /**
     * A video, then a short as a landscape lockup and one as a portrait lockup
     */
    private fun history(part: FeedPart): ShelfSectionMediaGroup {
        val lockups = APP_JSON.parseToJsonElement(TestHelpers.readResource(LOCKUPS)).jsonArray
        val items = JsonArray(listOf(lockups[VIDEO], lockups[LANDSCAPE_SHORT], lockups[PORTRAIT_SHORT]))
        val shelf = JsonObject(
            mapOf(
                "shelfRenderer" to JsonObject(
                    mapOf(
                        "content" to JsonObject(
                            mapOf(
                                "horizontalListRenderer" to JsonObject(mapOf("items" to items))
                            )
                        )
                    )
                )
            )
        )

        return ShelfSectionMediaGroup(APP_JSON.decodeFromJsonElement<Shelf>(shelf), MediaGroupOptions.create(MediaGroup.TYPE_HISTORY, part))
    }

    private companion object {
        const val LOCKUPS = "browse/tv/2026.11.05_shorts_lockups.json"
        const val LANDSCAPE_SHORT = 0
        const val PORTRAIT_SHORT = 1
        const val VIDEO = 2
        const val LANDSCAPE_SHORT_ID = "wE3LAFh5KVE"
        const val PORTRAIT_SHORT_ID = "L0wa-yh2iSk"
        const val VIDEO_ID = "rAaeBgOmDY8"
    }
}
