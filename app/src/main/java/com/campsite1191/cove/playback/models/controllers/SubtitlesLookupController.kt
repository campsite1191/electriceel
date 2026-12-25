package com.campsite1191.cove.playback.models.controllers

import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoService
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.ui.BusyState
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow

/**
 * Asks VISIONOS for the subtitles of a video whose client's answer had none at all (see MediaItemService#getSubtitlesObserve): TV
 * leaves out the captions of some videos, e.g. UyZ2OXwtpI0's styled ones (#174), and the player listed only "Subtitles disabled".
 * <br/>
 * Till VISIONOS has answered, "Subtitles disabled" is tentative: its rows in the subtitle lists show a spinner (see getBusyState).
 * Found, the video is loaded again with them, where it was, the spinner on till the player
 * has them; a subtitle list shown then is shown again with them (see PlayerUIController#onSubtitlesFound). The video's later loads
 * (e.g. the error fixer's reloads) take them at once, with no request.
 */
open class SubtitlesLookupController : BasePlayerController() {
    private val busyStateValue = BusyState()
    private var videoIdValue: String? = null

    /**
     * Of mVideoId, VISIONOS's: null while not known (not asked yet, asked, or the request failed), empty for none
     */
    private var foundValue: List<MediaSubtitle>? = null

    /**
     * When mFound came, elapsed realtime
     */
    private var foundMsValue = 0L

    /**
     * The load of the video running was given mFound (see onFormatInfo): the spinner till the player has them (see onVideoLoaded)
     */
    private var isLoadPending = false

    /**
     * The load running has loaded (see onVideoLoaded): its position is in place (see VideoStateController#onVideoLoaded)
     */
    private var isLoaded = false

    /**
     * Found before the load running had loaded: it's loaded again with them once it has (see onVideoLoaded). A reload before that
     * kept the position the player had before the start's own (UyZ2OXwtpI0&t=10 went on from 0:05, its answer came 0.44 s in).
     */
    private var isReloadDue = false
    private var lookupAction: Job? = null

    /**
     * On while it isn't known yet whether the video has subtitles its client's answer left out: "Subtitles disabled" is tentative
     * (see PlayerUIController#onSubtitleLongClicked). One for every video: off while none is looked for.
     */
    val busyState: BusyState get() = busyStateValue

    /**
     * Call before the player opens the video: the subtitles found before are put in its format info, or asked for
     *
     * @param client the name of the client the formats came from (see VideoLoaderController#getClientName), null when not known
     */
    fun onFormatInfo(video: Video, formatInfo: MediaItemFormatInfo, client: String?) {
        if (!Helpers.equals(videoIdValue, video.videoId)) {
            reset(video.videoId)
        }

        isLoadPending = false
        isLoaded = false
        // This load takes the ones found, if any (see below)
        isReloadDue = false

        // Put in by a load before (the format info cached is fetched again, see FormatInfoWrapper): looked at as its client gave it
        if (foundValue != null && formatInfo.subtitles === foundValue) {
            formatInfo.updateSubtitles(null)
        }

        if (!isLookupNeeded(formatInfo, client)) {
            // Its client's answer has them (e.g. VISIONOS's own), or there's no video to show them with
            Coroutines.disposeActions(lookupAction)
            busyStateValue.updateBusy(false)
            return
        }

        if (foundValue != null && !isFresh(foundMsValue, SystemClock.elapsedRealtime())) {
            foundValue = null
        }

        val found = foundValue

        if (found != null) {
            if (found.isNotEmpty()) {
                formatInfo.updateSubtitles(found)
                isLoadPending = true
            }

            busyStateValue.updateBusy(isLoadPending)
            return
        }

        // Before it's asked: an answer that's there at once (e.g. cached) turns it off
        busyStateValue.updateBusy(true)

        // Still asking (e.g. the error fixer reloaded the video meanwhile): its answer serves this load
        if (!Coroutines.isAnyActionRunning(lookupAction)) {
            lookUp(video.videoId)
        }
    }

    override fun onNewVideo(item: Video?) {
        if (item == null) {
            return
        }

        // Another video: the spinner isn't left on in its lists till its formats come
        if (!Helpers.equals(item.videoId, videoIdValue)) {
            reset(null)
            return
        }

        // The same video loaded again (e.g. the error fixer's reload): subtitles found meanwhile are its load's (see onFormatInfo),
        // not a reload of their own
        isLoaded = false
    }

    override fun onVideoLoaded(item: Video?) {
        if (item == null || !Helpers.equals(item.videoId, videoIdValue)) {
            return
        }

        isLoaded = true

        if (isReloadDue) {
            isReloadDue = false

            if (!reloadVideo()) {
                busyStateValue.updateBusy(false)
            }

            return
        }

        if (!isLoadPending) {
            return
        }

        isLoadPending = false
        busyStateValue.updateBusy(false)
        notifySubtitlesFound()
    }

    override fun onEngineReleased() {
        // The video's next load asks again, unless they're known by then
        Coroutines.disposeActions(lookupAction)
        isLoadPending = false
        isLoaded = false
        isReloadDue = false
        busyStateValue.updateBusy(false)
    }

    private fun lookUp(videoId: String?) {
        Log.d(TAG, String.format("%s: no captions in the answer, asking %s", videoId, SUBTITLES_CLIENT_NAME))

        lookupAction = getSubtitlesObserve(videoId)
            .subscribe(
                { subtitles -> onLookupDone(videoId, subtitles) },
                { error ->
                    Log.e(TAG, String.format("%s: can't look up the subtitles: %s", videoId, ErrorMessages.describe(error)))
                    onLookupDone(videoId, null)
                }
            )
    }

    /**
     * @param subtitles null when the request failed: not kept, the video's next load asks again
     */
    private fun onLookupDone(videoId: String?, subtitles: List<MediaSubtitle>?) {
        if (!Helpers.equals(videoId, videoIdValue)) {
            return
        }

        if (subtitles == null) {
            busyStateValue.updateBusy(false)
            return
        }

        foundValue = subtitles
        foundMsValue = SystemClock.elapsedRealtime()
        Log.d(TAG, String.format("%s: %s subtitles from %s", videoId, subtitles.size, SUBTITLES_CLIENT_NAME))

        if (subtitles.isEmpty()) {
            busyStateValue.updateBusy(false)
            return
        }

        // The player has the tracks of the source it opened: one with them is opened where the video is (see onFormatInfo), once
        // the load running has its position
        if (!isLoaded) {
            isReloadDue = true
        } else if (!reloadVideo()) {
            busyStateValue.updateBusy(false)
        }
    }

    /**
     * VISIONOS's subtitles of the video (see MediaItemService#getSubtitlesObserve)
     */
    @VisibleForTesting
    protected open fun getSubtitlesObserve(videoId: String?): Flow<List<MediaSubtitle>> = mediaItemService.getSubtitlesObserve(videoId)

    /**
     * The video loaded again, with the subtitles found (see onFormatInfo)
     *
     * @return false when there's no player to load it
     */
    @VisibleForTesting
    protected open fun reloadVideo(): Boolean {
        val loader = getController(VideoLoaderController::class.java)

        if (loader == null || playerProp == null) {
            return false
        }

        loader.reloadVideo(0, "subtitles_found")

        return true
    }

    /**
     * The player has the subtitles found: a subtitle list shown is shown again with them (see PlayerUIController#onSubtitlesFound)
     */
    @VisibleForTesting
    protected open fun notifySubtitlesFound() {
        val uiController = getController(PlayerUIController::class.java)

        if (uiController != null) {
            uiController.onSubtitlesFound()
        }
    }

    private fun reset(videoId: String?) {
        Coroutines.disposeActions(lookupAction)
        videoIdValue = videoId
        foundValue = null
        foundMsValue = 0
        isLoadPending = false
        isLoaded = false
        isReloadDue = false
        busyStateValue.updateBusy(false)
    }

    companion object {
        private val TAG = SubtitlesLookupController::class.java.simpleName

        /** VideoInfoService#SUBTITLES_CLIENT's name */
        private val SUBTITLES_CLIENT_NAME: String = VideoInfoService.SUBTITLES_CLIENT.name

        /**
         * How long the subtitles found serve the loads of the video: their URLs expired 7 h after VISIONOS's answer, the streams 6 h
         * after (2026-12-09). Past that, they're asked for again.
         */
        @VisibleForTesting
        const val FOUND_MAX_AGE_MS = 6 * 60 * 60 * 1_000L

        /**
         * The client's answer had no captions at all (see MediaItemFormatInfo#getSubtitles), and the player shows subtitles with what
         * it plays: not a live stream's (YouTube doesn't list its captions) nor the URL list's (a single file). Not when the client is
         * the one asked: its answer is the one there would be.
         */
        @VisibleForTesting
        fun isLookupNeeded(formatInfo: MediaItemFormatInfo, client: String?): Boolean = formatInfo.subtitles == null && !formatInfo.isUnplayable && !formatInfo.isLive &&
            (formatInfo.containsSabrFormats() || formatInfo.containsDashFormats()) &&
            SUBTITLES_CLIENT_NAME != client

        /**
         * @param foundMs when they came, elapsed realtime
         */
        @VisibleForTesting
        fun isFresh(foundMs: Long, nowMs: Long): Boolean = nowMs - foundMs < FOUND_MAX_AGE_MS
    }
}
