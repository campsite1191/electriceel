package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo

import java.time.Duration

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowSystemClock

/**
 * The order's first client refuses the session (LOGIN_REQUIRED, e.g. "confirm you're not a bot" signed out) and a later one plays
 * every video: the fetches begin at that one for a while, not at the refusing one each time (C4JB8CZX: 21 starts in 4 minutes each
 * paid 141-341 ms for the same refusal). See VideoInfoService#noteAnswers.
 */
@RunWith(RobolectricTestRunner::class)
class LoginSkipTest {
    private lateinit var first: AppClient
    private lateinit var second: AppClient

    @Before
    fun setUp() {
        service().resetClient()
        first = service().getNextClient()
        second = AppClient.valueOf(MediaServiceData.instance().getClientOrder()[1])
        assertNotEquals(first, second)
    }

    @After
    fun tearDown() {
        service().resetClient()
    }

    @Test
    fun twoVideosRefusedRunningBeginTheFetchesAtTheClientThatPlayed() {
        service().noteAnswers("video1", second, first, true)
        service().noteAnswers("video2", second, first, true)

        assertEquals(second, service().getNextClient())
        assertEquals(second, service().getNextClient("video3"))
    }

    /**
     * One video's refusal can be its own (e.g. its age): the others are asked of the first client as before
     */
    @Test
    fun oneVideoRefusedMovesNothing() {
        service().noteAnswers("video1", second, first, true)

        assertEquals(first, service().getNextClient())
    }

    /**
     * Each open counts: the DuneHD's WEB_EMBED refused one video opened again and again (0VE934JH, EZTWPPQ3, 5VDGKNSN), and counted once
     * a video, the skip never came
     */
    @Test
    fun theSameVideoRefusedAgainCountsAgain() {
        service().noteAnswers("video1", second, first, true)
        service().noteAnswers("video1", second, first, true)

        assertEquals(second, service().getNextClient())
    }

    /**
     * Another reason the first client didn't play (e.g. UNPLAYABLE) isn't the session's
     */
    @Test
    fun anotherRefusalMovesNothing() {
        service().noteAnswers("video1", second, first, false)
        service().noteAnswers("video2", second, first, false)

        assertEquals(first, service().getNextClient())
    }

    @Test
    fun theFirstClientIsAskedAgainAfterAWhile() {
        service().noteAnswers("video1", second, first, true)
        service().noteAnswers("video2", second, first, true)

        ShadowSystemClock.advanceBy(Duration.ofMillis(VideoInfoService.LOGIN_SKIP_MS))

        assertEquals(first, service().getNextClient())
    }

    /**
     * Asked again after the while, and refused again: past it at once, not after two more videos
     */
    @Test
    fun aRefusalAfterTheWhileSkipsItAgainAtOnce() {
        service().noteAnswers("video1", second, first, true)
        service().noteAnswers("video2", second, first, true)
        ShadowSystemClock.advanceBy(Duration.ofMillis(VideoInfoService.LOGIN_SKIP_MS))

        service().noteAnswers("video3", second, first, true)

        assertEquals(second, service().getNextClient())
    }

    @Test
    fun theFirstClientPlayingEndsTheSkip() {
        service().noteAnswers("video1", second, first, true)
        service().noteAnswers("video2", second, first, true)
        ShadowSystemClock.advanceBy(Duration.ofMillis(VideoInfoService.LOGIN_SKIP_MS))

        service().noteAnswers("video3", first, first, false)
        service().noteAnswers("video4", second, first, true)

        assertEquals(first, service().getNextClient())
    }

    /**
     * A switch of the error fixer goes where it switched to, as before
     */
    @Test
    fun aSwitchOfTheClientComesFirst() {
        val third = AppClient.valueOf(MediaServiceData.instance().getClientOrder()[2])
        service().noteAnswers("video1", third, first, true)
        service().noteAnswers("video2", third, first, true)

        // From the first client, the one the order has after it
        service().switchNextFormat(true)

        assertEquals(second, service().getNextClient())
    }

    /**
     * Another order (see MediaServiceData#setClientOrder): its first one is asked again
     */
    @Test
    fun aResetOfTheClientEndsTheSkip() {
        service().noteAnswers("video1", second, first, true)
        service().noteAnswers("video2", second, first, true)

        service().resetClient()

        assertEquals(first, service().getNextClient())
    }

    /**
     * DuneHD's WEB_EMBED, first in the user's own order, answered ERROR ("Видео недоступно") 8 times of 8, each video played by WEB
     * after it, about 19 s in all (R71TW3F4, 65FDWR9C, KK7V463C): it's skipped as a session's refusal is
     */
    @Test
    fun anErrorOfTheFirstClientIsSkippedToo() {
        service().noteAnswers("video1", second, first, VideoInfoService.isRefusal(answer("ERROR")))
        service().noteAnswers("video2", second, first, VideoInfoService.isRefusal(answer("ERROR")))

        assertEquals(second, service().getNextClient())
    }

    /**
     * Another status (e.g. UNPLAYABLE) isn't one, nor no answer
     */
    @Test
    fun whatARefusalIs() {
        assertTrue(VideoInfoService.isRefusal(answer("LOGIN_REQUIRED")))
        assertTrue(VideoInfoService.isRefusal(answer("ERROR")))
        assertFalse(VideoInfoService.isRefusal(answer("UNPLAYABLE")))
        assertFalse(VideoInfoService.isRefusal(answer("OK")))
        assertFalse(VideoInfoService.isRefusal(null))
    }

    private fun answer(status: String?): VideoInfo {
        val info = VideoInfo()
        val field = VideoInfo::class.java.getDeclaredField("mPlayabilityStatus")
        field.isAccessible = true
        field.set(info, status)

        return info
    }

    private fun service(): VideoInfoService = VideoInfoService.instance()
}
