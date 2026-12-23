package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A client picked for a video (e.g. in the player): the video's formats are asked of it first, the other videos' aren't (see
 * VideoInfoService#pickClient)
 */
@RunWith(RobolectricTestRunner::class)
class PickedClientTest {
    @After
    fun tearDown() {
        getService().clearPickedClient()
        getService().resetClient()
    }

    @Test
    fun thePickedClientIsAskedFirstForItsVideoOnly() {
        val usual = getService().getNextClient()
        val picked = getSecondOfTheOrder()
        assertNotEquals(usual, picked)

        getService().pickClient(VIDEO_ID, picked)

        assertEquals(picked, getService().getNextClient(VIDEO_ID))
        assertEquals(usual, getService().getNextClient("another"))
        assertEquals(usual, getService().getNextClient(null))
        // The next video's, as before
        assertEquals(usual, getService().getNextClient())
    }

    /**
     * Not of the order (e.g. the order changed since): the others would be asked round and round, never back to it
     */
    @Test
    fun aClientNotOfTheOrderIsLeftOut() {
        getService().pickClient(VIDEO_ID, AppClient.WEB_DUMMY)

        assertEquals(getService().getNextClient(), getService().getNextClient(VIDEO_ID))
    }

    /**
     * It failed (e.g. the error fixer's 403): the ones after it are asked
     */
    @Test
    fun aSwitchPastThePickedClientDropsIt() {
        getService().pickClient(VIDEO_ID, getSecondOfTheOrder())

        getService().switchNextFormat(true)

        assertFalse(getService().hasPickedClient())
        assertNull(getService().getPickedClient(VIDEO_ID))
    }

    @Test
    fun aClearedOneIsntAskedFirst() {
        getService().pickClient(VIDEO_ID, getSecondOfTheOrder())

        getService().clearPickedClient()

        assertNull(getService().getPickedClient(VIDEO_ID))
        assertEquals(getService().getNextClient(), getService().getNextClient(VIDEO_ID))
    }

    /**
     * By name, as the order has them: another name changes nothing
     */
    @Test
    fun aClientIsPickedByItsName() {
        YouTubeServiceManager.instance().pickClient(VIDEO_ID, "NOT_A_CLIENT")
        assertFalse(getService().hasPickedClient())

        YouTubeServiceManager.instance().pickClient(VIDEO_ID, getSecondOfTheOrder().name)
        assertEquals(getSecondOfTheOrder(), getService().getPickedClient(VIDEO_ID))
    }

    private fun getSecondOfTheOrder(): AppClient {
        return AppClient.valueOf(MediaServiceData.instance().getClientOrder()[1])
    }

    private fun getService(): VideoInfoService {
        return VideoInfoService.instance()
    }

    companion object {
        private const val VIDEO_ID = "bNAlycU0Xzg"
    }
}
