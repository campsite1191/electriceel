package com.campsite1191.cove.media.youtubeapi.service.internal

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaServiceDataTest {
    @Test
    fun testThatShortsHiddenEverywhereStayHiddenEverywhere() {
        val hidden = SHORTS_ALL_OLD or MediaServiceData.CONTENT_MIXES

        assertEquals(hidden or MediaServiceData.CONTENT_SHORTS_ALL, MediaServiceData.migrateShortsSections(hidden))
    }

    @Test
    fun testThatShortsHiddenInSomeSectionsStayAsTheyAre() {
        val hidden = SHORTS_ALL_OLD and MediaServiceData.CONTENT_SHORTS_SEARCH.inv()

        assertEquals(hidden, MediaServiceData.migrateShortsSections(hidden))
    }

    @Test
    fun testThatShortsHiddenEverywhereExceptTrendingStayAsTheyAre() {
        val hidden = SHORTS_ALL_OLD and MediaServiceData.CONTENT_SHORTS_TRENDING_OLD.inv()

        assertEquals(hidden, MediaServiceData.migrateShortsSections(hidden))
    }

    @Test
    fun testThatHidingShortsEverywhereLeavesOutTheRemovedTrending() {
        assertEquals(0, MediaServiceData.CONTENT_SHORTS_ALL and MediaServiceData.CONTENT_SHORTS_TRENDING_OLD)
    }

    /**
     * History has its shorts on a row of their own: the shorts hidden everywhere are the ones of the options there are
     */
    @Test
    fun testThatHidingShortsEverywhereLeavesOutHistory() {
        assertEquals(0, MediaServiceData.CONTENT_SHORTS_ALL and MediaServiceData.CONTENT_SHORTS_HISTORY)
    }

    @Test
    fun testThatTheDefaultStaysAsItIs() {
        val hidden = MediaServiceData.CONTENT_SHORTS_SUBSCRIPTIONS or MediaServiceData.CONTENT_SHORTS_HISTORY or
            MediaServiceData.CONTENT_SHORTS_NEWS or MediaServiceData.CONTENT_UPCOMING_HOME

        assertEquals(hidden, MediaServiceData.migrateShortsSections(hidden))
    }

    @Test
    fun testThatTheQuickTogglesOnLeaveTheOptionsAsTheyAre() {
        assertEquals(WATCHED_AND_SHORTS, MediaServiceData.getHiddenContent(WATCHED_AND_SHORTS, false, false))
    }

    /**
     * Off, the watched quick toggle shows the watched videos of Home and Subscriptions: the other options still apply
     */
    @Test
    fun testThatTheWatchedQuickToggleOffShowsOnlyTheWatchedVideos() {
        assertEquals(
            MediaServiceData.CONTENT_SHORTS_HOME or MediaServiceData.CONTENT_MIXES,
            MediaServiceData.getHiddenContent(WATCHED_AND_SHORTS, false, true)
        )
    }

    @Test
    fun testThatTheShortsQuickToggleOffLeavesTheWatchedVideosHidden() {
        assertEquals(
            MediaServiceData.CONTENT_WATCHED_ALL or MediaServiceData.CONTENT_MIXES,
            MediaServiceData.getHiddenContent(WATCHED_AND_SHORTS, true, false)
        )
    }

    @Test
    fun testThatBothQuickTogglesOffLeaveTheOtherOptions() {
        assertEquals(MediaServiceData.CONTENT_MIXES, MediaServiceData.getHiddenContent(WATCHED_AND_SHORTS, true, true))
    }

    @Test
    fun testThatNoOrderIsTheDefaultOrder() {
        assertEquals(DEFAULT_CLIENTS, MediaServiceData.orderClients(null, DEFAULT_CLIENTS))
        assertEquals(DEFAULT_CLIENTS, MediaServiceData.orderClients(emptyList(), DEFAULT_CLIENTS))
    }

    @Test
    fun testThatTheOrderIsKept() {
        val order = listOf("IOS", "WEB", "TV", "VISIONOS")

        assertEquals(order, MediaServiceData.orderClients(order, DEFAULT_CLIENTS))
    }

    @Test
    fun testThatTheClientsNotInTheOrderComeAfterItInTheDefaultOrder() {
        assertEquals(listOf("WEB", "TV", "VISIONOS", "IOS"), MediaServiceData.orderClients(listOf("WEB"), DEFAULT_CLIENTS))
    }

    @Test
    fun testThatTheOnesNotClientsAndTheOnesThereTwiceAreLeftOut() {
        assertEquals(
            listOf("IOS", "TV", "VISIONOS", "WEB"),
            MediaServiceData.orderClients(listOf("IOS", "ANDROID", "IOS", "TV"), DEFAULT_CLIENTS)
        )
    }

    private companion object {
        private val SHORTS_ALL_OLD = MediaServiceData.CONTENT_SHORTS_HOME or MediaServiceData.CONTENT_SHORTS_SEARCH or
            MediaServiceData.CONTENT_SHORTS_SUBSCRIPTIONS or MediaServiceData.CONTENT_SHORTS_HISTORY or MediaServiceData.CONTENT_SHORTS_TRENDING_OLD or
            MediaServiceData.CONTENT_SHORTS_CHANNEL or MediaServiceData.CONTENT_SHORTS_NEWS

        private val WATCHED_AND_SHORTS = MediaServiceData.CONTENT_WATCHED_HOME or MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS or
            MediaServiceData.CONTENT_SHORTS_HOME or MediaServiceData.CONTENT_MIXES

        private val DEFAULT_CLIENTS = listOf("TV", "VISIONOS", "WEB", "IOS")
    }
}
