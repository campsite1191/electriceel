package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Each client asked for a video has a playback nonce of its own (see VideoInfoService#firstInfoWith), and the history goes with the
 * nonce of the request that gave what's played (see TrackingService#updateWatchTime).
 */
@RunWith(RobolectricTestRunner::class)
class PlaybackNonceTest {
    @After
    fun tearDown() {
        AppService.instance().setClientPlaybackNonce(null)
    }

    /**
     * The first round's answer is played by the second (see VideoInfoService#firstPlayable), after other clients were asked: the
     * playback's nonce is the one its request went with, not the last client's
     */
    @Test
    fun anAnswerPlayedLaterHasItsOwnNonce() {
        val appService = AppService.instance()
        val first = VideoInfo()
        val second = VideoInfo()

        appService.setClientPlaybackNonce("first")
        VideoInfoService.keepPlaybackNonce(first)

        // The next client's request: its own
        appService.resetClientPlaybackNonce()
        assertNull(appService.peekClientPlaybackNonce())
        appService.setClientPlaybackNonce("second")
        VideoInfoService.keepPlaybackNonce(second)

        VideoInfoService.usePlaybackNonceOf(first)

        assertEquals("first", appService.peekClientPlaybackNonce())
        assertEquals("second", second.getPlaybackNonce())
    }

    /**
     * A client that gave no answer has nothing to keep one with
     */
    @Test
    fun noAnswerKeepsNone() {
        AppService.instance().setClientPlaybackNonce("kept")

        VideoInfoService.keepPlaybackNonce(null)

        assertEquals("kept", AppService.instance().peekClientPlaybackNonce())
    }
}
