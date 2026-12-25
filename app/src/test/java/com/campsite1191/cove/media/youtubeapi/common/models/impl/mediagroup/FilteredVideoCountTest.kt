package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.gen.shelves
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.TestHelpers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The videos a row loses to the filters of the service are counted, so the app can tell a row left with cards only
 * (e.g. "More music" of "Listen again" with Hide watched videos from Subscriptions)
 */
@RunWith(RobolectricTestRunner::class)
class FilteredVideoCountTest {
    @After
    fun tearDown() {
        MediaServiceData.instance.updateContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, false)
    }

    @Test
    fun watchedVideoIsCounted() {
        MediaServiceData.instance.updateContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true)

        val row = subscriptionsRow()

        assertEquals(listOf(UNWATCHED_ID), row.mediaItems!!.map { it?.videoId })
        assertEquals(1, row.filteredVideoCount)
    }

    @Test
    fun nothingIsCountedWhenNothingIsFiltered() {
        val row = subscriptionsRow()

        assertEquals(listOf(WATCHED_ID, UNWATCHED_ID), row.mediaItems!!.map { it?.videoId })
        assertEquals(0, row.filteredVideoCount)
    }

    /**
     * Asked before the items, it's still their count
     */
    @Test
    fun countIsKnownBeforeTheItems() {
        MediaServiceData.instance.updateContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true)

        assertEquals(1, subscriptionsRow().filteredVideoCount)
    }

    /**
     * Two videos, the first 100% watched
     */
    private fun subscriptionsRow() = ShelfSectionMediaGroup(
        APP_JSON.decodeFromString<WatchNextResultContinuation>(TestHelpers.readResource(HOME_CONTINUATION)).shelves!![0]!!,
        MediaGroupOptions.create(MediaGroup.TYPE_SUBSCRIPTIONS)
    )

    private companion object {
        const val HOME_CONTINUATION = "browse/tv/2025.07.30_home_continuation.json"
        const val WATCHED_ID = "9ce6Sve_Qk0"
        const val UNWATCHED_ID = "hdKkBiaPELo"
    }
}
