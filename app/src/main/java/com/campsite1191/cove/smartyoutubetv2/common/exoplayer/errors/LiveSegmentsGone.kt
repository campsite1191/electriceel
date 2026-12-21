package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors

import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * Whether a live stream's segments are gone: both its tracks answer HTTP 404, and neither has loaded a segment since its first one,
 * for GONE_MS. The stream ended, or its URLs aren't served anymore: asked again, they answer 404 again, and a reload asks for the same
 * ones (FVNAAYZD: a stream that stopped at 1:00:01 answered 404 on both tracks for two minutes, through three stall reloads). A 404
 * that a load follows was the live edge's: its newest segment wasn't there yet (see TrackErrorFixer).<br></br>
 * Of one video: another one's 404 starts over. Told on the main thread, as the player's events are.
 */
class LiveSegmentsGone {
    private var videoId: String? = null
    private var videoNotFoundMs = -1L
    private var audioNotFoundMs = -1L
    private var lastNotFoundMs = -1L

    /**
     * A segment of the track answered 404
     *
     * @param nowMs e.g. SystemClock#elapsedRealtime
     * @return how long the segments of both tracks have been gone (see the class), -1 when they aren't
     */
    fun onNotFound(videoId: String?, isVideo: Boolean, nowMs: Long): Long {
        if (!Helpers.equals(videoId, this.videoId) || lastNotFoundMs >= 0 && nowMs - lastNotFoundMs >= STALE_MS) {
            this.videoId = videoId
            videoNotFoundMs = -1
            audioNotFoundMs = -1
        }

        lastNotFoundMs = nowMs

        if (isVideo && videoNotFoundMs < 0) {
            videoNotFoundMs = nowMs
        } else if (!isVideo && audioNotFoundMs < 0) {
            audioNotFoundMs = nowMs
        }

        if (videoNotFoundMs < 0 || audioNotFoundMs < 0) {
            return -1
        }

        val goneMs = nowMs - maxOf(videoNotFoundMs, audioNotFoundMs)

        return if (goneMs >= GONE_MS) goneMs else -1
    }

    /**
     * A segment of the track loaded: its 404s were the live edge's, or its URLs are served again (e.g. new ones, fetched again)
     */
    fun onLoaded(isVideo: Boolean) {
        if (isVideo) {
            videoNotFoundMs = -1
        } else {
            audioNotFoundMs = -1
        }
    }

    private companion object {
        /**
         * Far longer than the live edge keeps a segment waiting: a segment is 1 to 5 s of the stream, and a 404 is tried again within 5 s
         * (see DashDefaultLoadErrorHandlingPolicy)
         */
        const val GONE_MS = 15_000L

        /**
         * A 404 this long after the one before starts over: those were of a playback before (e.g. the video opened again later). The
         * segments gone answer 404 more often, a reload's wait included.
         */
        const val STALE_MS = 60_000L
    }
}
