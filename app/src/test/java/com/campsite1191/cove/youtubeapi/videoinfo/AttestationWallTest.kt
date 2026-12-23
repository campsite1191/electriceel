package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The DuneHD (WebView 83) never got WEB's attestation: past its grace period, WEB's SABR stream held back the media and the app switched
 * the client, yet each open began at the user's WEB_EMBED and WEB again (0VE934JH #1, EZTWPPQ3 #1, 5VDGKNSN #1: 13.6 s starts). A
 * client at the wall is asked after the others for a while (see VideoInfoService#onAttestationWall).
 */
@RunWith(RobolectricTestRunner::class)
class AttestationWallTest {
    @Before
    fun setUp() {
        getService().clearAttestationWalls()
        getService().clearPickedClient()
    }

    @After
    fun tearDown() {
        getService().clearAttestationWalls()
        getService().clearPickedClient()
    }

    @Test
    fun aClientAtTheWallIsAskedLast() {
        assertEquals(DUNE_ORDER.toList(), getService().getAskOrder(null, DUNE_ORDER, AppClient.WEB_EMBED))

        getService().onAttestationWall(AppClient.WEB)

        assertEquals(
            listOf(AppClient.WEB_EMBED, AppClient.TV, AppClient.VISIONOS, AppClient.WEB),
            getService().getAskOrder(null, DUNE_ORDER, AppClient.WEB_EMBED)
        )
        // Begun at it (e.g. the login skip's), it's still last
        assertEquals(
            listOf(AppClient.TV, AppClient.VISIONOS, AppClient.WEB_EMBED, AppClient.WEB),
            getService().getAskOrder(null, DUNE_ORDER, AppClient.WEB)
        )
    }

    /**
     * Picked for the video (e.g. by the user in the player): asked first, as picked
     */
    @Test
    fun aClientPickedForTheVideoIsAskedFirstAtTheWallToo() {
        getService().onAttestationWall(AppClient.WEB)
        getService().pickClient("K4-VOm7uob8", AppClient.WEB)

        assertEquals(AppClient.WEB, getService().getAskOrder("K4-VOm7uob8", DUNE_ORDER, AppClient.WEB)[0])
    }

    /**
     * Kept for the runs after this one: what's kept is read back, the walls whose time has passed left out
     */
    @Test
    fun theWallsAreKeptTillTheirTime() {
        val now = System.currentTimeMillis()
        val walls = VideoInfoService.readWalls("WEB:" + (now + 60_000) + ",TV:" + (now - 1) + ",NOT_A_CLIENT:" + (now + 60_000))

        assertEquals(mapOf(AppClient.WEB to now + 60_000), walls)
        assertEquals("WEB:" + (now + 60_000), VideoInfoService.writeWalls(walls))
        assertTrue(VideoInfoService.readWalls(null).isEmpty())
    }

    @Test
    fun aWallIsForAWhile() {
        getService().onAttestationWall(AppClient.WEB)

        assertTrue(getService().isAtAttestationWall(AppClient.WEB))
        assertFalse(getService().isAtAttestationWall(AppClient.TV))
    }

    private companion object {
        private val DUNE_ORDER = arrayOf(AppClient.WEB_EMBED, AppClient.WEB, AppClient.TV, AppClient.VISIONOS)

        private fun getService(): VideoInfoService = VideoInfoService.instance()
    }
}
