package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.gen.Shelf
import com.campsite1191.cove.util.TestHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Playlists section by title, so that they don't move around (the default), or as YouTube gives it, the latest edited first
 * (Sort options, issue #121). Its next pages keep the order (see BrowseService.continueGroupTV).
 */
@RunWith(RobolectricTestRunner::class)
class PlaylistsSectionOrderTest {
    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
    }

    @Test
    fun byTitleByDefault() {
        val section = section(MediaGroupOptions.create(MediaGroup.TYPE_USER_PLAYLISTS))

        assertEquals(listOf(RANKING, RED_BUS, CLIMATE, TRYING), section.mediaItems!!.map { it?.title })
        assertTrue(section.playlistsByTitle)
    }

    @Test
    fun lastEditedAsYouTubeGivesIt() {
        val section = section(MediaGroupOptions.create(MediaGroup.TYPE_USER_PLAYLISTS, playlistsByTitle = false))

        assertEquals(listOf(TRYING, RANKING, CLIMATE, RED_BUS), section.mediaItems!!.map { it?.title })
        assertFalse(section.playlistsByTitle)
    }

    /**
     * Four lockups, as the cards of the section: not by title as YouTube gives them
     */
    private fun section(options: MediaGroupOptions): ShelfSectionMediaGroup {
        val lockups = APP_JSON.parseToJsonElement(TestHelpers.readResource(LOCKUPS)).jsonArray
        val shelf = JsonObject(
            mapOf(
                "shelfRenderer" to JsonObject(
                    mapOf(
                        "content" to JsonObject(
                            mapOf(
                                "horizontalListRenderer" to JsonObject(mapOf("items" to lockups))
                            )
                        )
                    )
                )
            )
        )

        return ShelfSectionMediaGroup(APP_JSON.decodeFromJsonElement<Shelf>(shelf), options)
    }

    private companion object {
        const val LOCKUPS = "browse/tv/2026.11.05_shorts_lockups.json"
        const val TRYING = "TRYING 3 BRITISH MYSTERY DRINKS"
        const val RANKING = "Ranking TOP British Drinks 🥤"
        const val CLIMATE = "The Climate Disaster We Were Warned About Has Begun"
        const val RED_BUS = "Red Bus Russ"
    }
}
