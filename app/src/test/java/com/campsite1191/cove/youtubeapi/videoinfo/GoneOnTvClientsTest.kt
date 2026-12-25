package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 4Z0TV6X2 #1, #2: every client said "This video is unavailable" (ERROR), and asking them all took 7-9 s, WEB's poToken 5.4-5.7 s of
 * it. In 1,432 starts no client played a video after a TV client had said so: the others aren't asked once the TV clients all have.
 */
@RunWith(RobolectricTestRunner::class)
class GoneOnTvClientsTest {
    @Test
    fun goneOnEveryTvClient() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = answer("ERROR")
        answers[AppClient.TV_SAMSUNG] = answer("ERROR")
        answers[AppClient.VISIONOS] = answer("ERROR")
        assertFalse(VideoInfoService.isGoneOnTvClients(ORDER, answers))

        answers[AppClient.TV_DOWNGRADED] = answer("ERROR")
        assertTrue(VideoInfoService.isGoneOnTvClients(ORDER, answers))
    }

    /**
     * One said otherwise, or gave no answer: the others are asked as before
     */
    @Test
    fun notGoneWhenATvClientSaidOtherwise() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = answer("ERROR")
        answers[AppClient.TV_SAMSUNG] = answer("LOGIN_REQUIRED")
        answers[AppClient.VISIONOS] = answer("ERROR")
        answers[AppClient.TV_DOWNGRADED] = answer("ERROR")
        assertFalse(VideoInfoService.isGoneOnTvClients(ORDER, answers))

        answers[AppClient.TV_SAMSUNG] = null
        assertFalse(VideoInfoService.isGoneOnTvClients(ORDER, answers))
    }

    /**
     * YYPVQBK7 #1, a private video: the TV clients that send the account said ERROR, VISIONOS (which doesn't) asked for a sign-in
     */
    @Test
    fun aSignInAskedByVisionOsIsntOtherwise() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = answer("ERROR")
        answers[AppClient.TV_SAMSUNG] = answer("ERROR")
        answers[AppClient.VISIONOS] = answer("LOGIN_REQUIRED")
        answers[AppClient.TV_DOWNGRADED] = answer("ERROR")

        assertTrue(VideoInfoService.isGoneOnTvClients(ORDER, answers))
    }

    /**
     * VISIONOS refused it for the viewer's age, or it's the only TV client that answered: the others are asked as before
     */
    @Test
    fun aSignInAskedByVisionOsAloneOrForTheAgeIsOtherwise() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = answer("ERROR")
        answers[AppClient.TV_SAMSUNG] = answer("ERROR")
        val ageGated = answer("LOGIN_REQUIRED")
        val ageGateReason = VideoInfo::class.java.getDeclaredField("ageGateReason")
        ageGateReason.isAccessible = true
        ageGateReason.set(ageGated, 1)
        answers[AppClient.VISIONOS] = ageGated
        answers[AppClient.TV_DOWNGRADED] = answer("ERROR")
        assertFalse(VideoInfoService.isGoneOnTvClients(ORDER, answers))

        val visionOsOnly = HashMap<AppClient, VideoInfo?>()
        visionOsOnly[AppClient.VISIONOS] = answer("LOGIN_REQUIRED")
        assertFalse(VideoInfoService.isGoneOnTvClients(arrayOf(AppClient.VISIONOS, AppClient.WEB), visionOsOnly))
    }

    /**
     * WEB_EMBED says ERROR of a video that can't be embedded, which WEB_SAFARI and IOS played (97MSK8B6): not one of them
     */
    @Test
    fun webEmbedsErrorIsntGone() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.WEB_EMBED] = answer("ERROR")

        assertFalse(
            VideoInfoService.isGoneOnTvClients(
                arrayOf(AppClient.WEB_EMBED, AppClient.WEB_SAFARI, AppClient.IOS),
                answers
            )
        )
    }

    /**
     * An order without some of them: the ones it has
     */
    @Test
    fun theOrdersTvClientsOnly() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = answer("ERROR")
        answers[AppClient.VISIONOS] = answer("ERROR")

        assertTrue(
            VideoInfoService.isGoneOnTvClients(
                arrayOf(
                    AppClient.WEB_EMBED,
                    AppClient.WEB,
                    AppClient.TV,
                    AppClient.VISIONOS
                ),
                answers
            )
        )
    }

    /**
     * 38SJBX4C #2: TV, TV_SAMSUNG and TV_DOWNGRADED said "Sign in to your primary account to confirm your age" (UNPLAYABLE), VISIONOS
     * "Sign in to confirm your age", each refused for the age: the others weren't asked anymore. One that isn't, or isn't asked yet:
     * they are.
     */
    @Test
    fun ageGatedOnEveryTvClient() {
        val answers = HashMap<AppClient, VideoInfo?>()
        answers[AppClient.TV] = ageGated("UNPLAYABLE")
        answers[AppClient.TV_SAMSUNG] = ageGated("UNPLAYABLE")
        answers[AppClient.VISIONOS] = ageGated("LOGIN_REQUIRED")
        assertFalse(VideoInfoService.isAgeGatedOnTvClients(ORDER, answers))

        answers[AppClient.TV_DOWNGRADED] = answer("LOGIN_REQUIRED")
        assertFalse(VideoInfoService.isAgeGatedOnTvClients(ORDER, answers))

        answers[AppClient.TV_DOWNGRADED] = ageGated("UNPLAYABLE")
        assertTrue(VideoInfoService.isAgeGatedOnTvClients(ORDER, answers))
        assertFalse(VideoInfoService.isAgeGatedOnTvClients(arrayOf(AppClient.WEB, AppClient.IOS), answers))
    }

    private companion object {
        private val ORDER = arrayOf(
            AppClient.TV,
            AppClient.TV_SAMSUNG,
            AppClient.VISIONOS,
            AppClient.TV_DOWNGRADED,
            AppClient.WEB,
            AppClient.WEB_EMBED,
            AppClient.IOS
        )

        private fun ageGated(status: String): VideoInfo {
            val info = answer(status)
            val ageGateReason = VideoInfo::class.java.getDeclaredField("ageGateReason")
            ageGateReason.isAccessible = true
            ageGateReason.set(info, 1)

            return info
        }

        private fun answer(status: String): VideoInfo {
            val info = VideoInfo()
            val field = VideoInfo::class.java.getDeclaredField("playabilityStatusValue")
            field.isAccessible = true
            field.set(info, status)

            return info
        }
    }
}
