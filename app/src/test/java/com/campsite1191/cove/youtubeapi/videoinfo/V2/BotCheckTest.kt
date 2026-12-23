package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import java.io.IOException
import javax.net.ssl.SSLHandshakeException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * N888ND4C #9-#15: TV_SAMSUNG's streams answered 403, each video was moved to VISIONOS, which asked for a sign-in every time ("Sign in to
 * confirm you're not a bot"), and TV_DOWNGRADED played. A client at the bot check is asked after the others for a while (see
 * VideoInfoService#noteBotChecks). #25-#36: WEB's poToken failed TLS to www.google.com after four clients had answered, and ended the
 * fetch (see VideoInfoService#isOwnConnectionFailure).
 */
@RunWith(RobolectricTestRunner::class)
class BotCheckTest {
    @Before
    fun setUp() {
        getService().clearBotChecks()
        getService().clearPickedClient()
    }

    @After
    fun tearDown() {
        getService().clearBotChecks()
        getService().clearPickedClient()
    }

    @Test
    fun aClientThatAskedForASignInOfAVideoAnotherPlayedIsAskedLast() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.VISIONOS] = answer("LOGIN_REQUIRED")
        answers[AppClient.TV_DOWNGRADED] = answer("OK")

        getService().noteBotChecks(answers, AppClient.TV_DOWNGRADED)

        assertTrue(getService().isAtBotCheck(AppClient.VISIONOS))
        assertFalse(getService().isAtBotCheck(AppClient.TV_DOWNGRADED))
        // Switched to it (switch_next_client_now): the fetch begins past it
        assertEquals(listOf(AppClient.TV_DOWNGRADED, AppClient.WEB, AppClient.TV, AppClient.TV_SAMSUNG, AppClient.VISIONOS),
            getService().getAskOrder(null, ORDER, AppClient.VISIONOS))
    }

    /**
     * Picked for the video (e.g. by the user in the player): asked first, as picked
     */
    @Test
    fun aClientPickedForTheVideoIsAskedFirstAtTheBotCheckToo() {
        getService().noteBotChecks(answers(AppClient.VISIONOS, answer("LOGIN_REQUIRED")), AppClient.TV_DOWNGRADED)
        getService().pickClient(VIDEO_ID, AppClient.VISIONOS)

        assertEquals(AppClient.VISIONOS, getService().getAskOrder(VIDEO_ID, ORDER, AppClient.VISIONOS).first())
    }

    /**
     * Refused for the viewer's age, or for another reason (e.g. blocked in the country): the video's, not the session's
     */
    @Test
    fun onlyASignInNotForTheAgeIsTheBotCheck() {
        getService().noteBotChecks(answers(AppClient.VISIONOS, ageGated("LOGIN_REQUIRED")), AppClient.TV_DOWNGRADED)
        getService().noteBotChecks(answers(AppClient.TV, answer("UNPLAYABLE")), AppClient.TV_DOWNGRADED)

        assertFalse(getService().isAtBotCheck(AppClient.VISIONOS))
        assertFalse(getService().isAtBotCheck(AppClient.TV))
        assertEquals(ORDER.toList(), getService().getAskOrder(null, ORDER, AppClient.TV))
    }

    /**
     * It played a video since: the bot check is over
     */
    @Test
    fun aClientThatPlaysIsNoLongerAtTheBotCheck() {
        getService().noteBotChecks(answers(AppClient.VISIONOS, answer("LOGIN_REQUIRED")), AppClient.TV_DOWNGRADED)
        getService().noteBotChecks(answers(AppClient.VISIONOS, answer("OK")), AppClient.VISIONOS)

        assertFalse(getService().isAtBotCheck(AppClient.VISIONOS))
    }

    /**
     * Another client answered: the failure is the client's own (e.g. its poToken's host), the next one is asked. None did: the network
     * may be down, the fetch fails as before. Not a connection's failure: thrown as before.
     */
    @Test
    fun aClientThatCouldNotConnectAfterAnotherAnsweredIsPassed() {
        val tls: RuntimeException = IllegalStateException("Interrupted OkHttp request to https://www.google.com/js/th/x.js",
            SSLHandshakeException("Connection closed by peer"))
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = null

        assertFalse(VideoInfoService.isOwnConnectionFailure(tls, answers))

        answers[AppClient.TV_SAMSUNG] = answer("UNPLAYABLE")

        assertTrue(VideoInfoService.isOwnConnectionFailure(tls, answers))
        assertFalse(VideoInfoService.isOwnConnectionFailure(IllegalStateException("Unexpected token", IOException()), answers))
    }

    private companion object {
        private val ORDER = arrayOf(AppClient.TV, AppClient.TV_SAMSUNG, AppClient.VISIONOS, AppClient.TV_DOWNGRADED, AppClient.WEB)
        private const val VIDEO_ID = "YiJJlaOeEsA"

        private fun answers(client: AppClient, answer: VideoInfo): Map<AppClient, VideoInfo?> {
            return mapOf(client to answer)
        }

        private fun ageGated(status: String): VideoInfo {
            val info = answer(status)
            val ageGateReason = VideoInfo::class.java.getDeclaredField("mAgeGateReason")
            ageGateReason.isAccessible = true
            ageGateReason.set(info, 1)

            return info
        }

        private fun answer(status: String): VideoInfo {
            val info = VideoInfo()
            val field = VideoInfo::class.java.getDeclaredField("mPlayabilityStatus")
            field.isAccessible = true
            field.set(info, status)

            return info
        }

        private fun getService(): VideoInfoService {
            return VideoInfoService.instance()
        }
    }
}
