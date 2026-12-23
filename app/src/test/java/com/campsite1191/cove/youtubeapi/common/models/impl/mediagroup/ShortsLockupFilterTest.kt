package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import androidx.core.view.isNotEmpty
import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.aislist.SearchLockupsApiMock
import com.campsite1191.cove.media.youtubeapi.browse.gen.Shelf
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest
import com.campsite1191.cove.media.youtubeapi.next.mock.MockUtils
import com.campsite1191.cove.media.youtubeapi.search.gen.getSections
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.TestHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Hide shorts removes the shorts TV gives as lockups (issue #68)
 */
@RunWith(RobolectricTestRunner::class)
class ShortsLockupFilterTest {
    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        RetrofitOkHttpHelper.disableCompression = true
    }

    @After
    fun tearDown() {
        MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_SHORTS_ALL, false)
    }

    /**
     * A row of videos of Home with a short in it, like "Snacks and more"
     */
    @Test
    fun homeRowHidesItsShortLockups() {
        assertEquals(listOf(VIDEO_ID, LANDSCAPE_SHORT_ID, PORTRAIT_SHORT_ID), homeRow().map { it.videoId })
        assertEquals(listOf(false, true, true), homeRow().map { it.isShorts })

        MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_SHORTS_HOME, true)

        assertEquals(listOf(VIDEO_ID), homeRow().map { it.videoId })
    }

    @Test
    fun searchHidesItsShortLockups() {
        val all = search()
        val shorts = all.filter { it.isShorts }
        assertEquals(SEARCH_SHORTS, shorts.size)

        MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_SHORTS_SEARCH, true)

        val left = search()
        // Every short, marked or not, as everything tells them (see YouTubeHelper.isShort)
        val videos = all.filterNot { YouTubeHelper.isShort(it, false) }
        assertEquals(videos.map { it.videoId to it.channelId }, left.map { it.videoId to it.channelId })
        assertTrue(left.isNotEmpty())
    }

    private fun homeRow(): List<MediaItem> {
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

        return ShelfSectionMediaGroup(APP_JSON.decodeFromJsonElement<Shelf>(shelf), MediaGroupOptions.create(MediaGroup.TYPE_HOME))
            .mediaItems!!.filterNotNull()
    }

    private fun search(): List<MediaItem> {
        val api = MockUtils.mockWithJson(SearchLockupsApiMock::class.java)

        return api.getSearchResult(innertubeRequest(AppClient.TV) { includeDefaultVisitorData = false }).execute().body()!!.getSections()!!
            .flatMap { SearchSectionMediaGroup(it!!).mediaItems?.filterNotNull() ?: emptyList() }
    }

    private companion object {
        const val LOCKUPS = "browse/tv/2026.11.05_shorts_lockups.json"
        const val LANDSCAPE_SHORT = 0
        const val PORTRAIT_SHORT = 1
        const val VIDEO = 2
        const val LANDSCAPE_SHORT_ID = "wE3LAFh5KVE"
        const val PORTRAIT_SHORT_ID = "L0wa-yh2iSk"
        const val VIDEO_ID = "rAaeBgOmDY8"

        // The lockups of type LOCKUP_CONTENT_TYPE_SHORT in search/2026.10.05_search_lockups.json
        const val SEARCH_SHORTS = 52
    }
}
