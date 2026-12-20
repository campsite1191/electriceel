package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.BusyState
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStart
import com.liskovsoft.smartyoutubetv2.common.utils.ErrorMessages
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService
import io.reactivex.Observable
import io.reactivex.disposables.Disposable

/**
 * Asks VISIONOS for the subtitles of a video whose client's answer had none at all (see MediaItemService#getSubtitlesObserve): TV
 * leaves out the captions of some videos, e.g. UyZ2OXwtpI0's styled ones (#174), and the player listed only "Subtitles disabled".
 * <br/>
 * Till VISIONOS has answered, "Subtitles disabled" is tentative: its rows in the subtitle lists show a spinner (see getBusyState).
 * Found, the video is loaded again with them, where it was (see VideoStart#REASON_SUBTITLES_FOUND), the spinner on till the player
 * has them; a subtitle list shown then is shown again with them (see PlayerUIController#onSubtitlesFound). The video's later loads
 * (e.g. the error fixer's reloads) take them at once, with no request.
 */
class SubtitlesLookupController : BasePlayerController() {
    private val mBusyState = BusyState()
    private var mVideoId: String? = null

    /**
     * Of mVideoId, VISIONOS's: null while not known (not asked yet, asked, or the request failed), empty for none
     */
    @Nullable
    private var mFound: List<MediaSubtitle>? = null

    /**
     * When mFound came, elapsed realtime
     */
    private var mFoundMs = 0L

    /**
     * The load of the video running was given mFound (see onFormatInfo): the spinner till the player has them (see onVideoLoaded)
     */
    private var mIsLoadPending = false

    /**
     * The load running has loaded (see onVideoLoaded): its position is in place (see VideoStateController#onVideoLoaded)
     */
    private var mIsLoaded = false

    /**
     * Found before the load running had loaded: it's loaded again with them once it has (see onVideoLoaded). A reload before that
     * kept the position the player had before the start's own (UyZ2OXwtpI0&t=10 went on from 0:05, its answer came 0.44 s in).
     */
    private var mIsReloadDue = false
    private var mLookupAction: Disposable? = null

    /**
     * On while it isn't known yet whether the video has subtitles its client's answer left out: "Subtitles disabled" is tentative
     * (see PlayerUIController#onSubtitleLongClicked). One for every video: off while none is looked for.
     */
    fun getBusyState(): BusyState = mBusyState

    /**
     * Call before the player opens the video: the subtitles found before are put in its format info, or asked for
     *
     * @param client the name of the client the formats came from (see VideoLoaderController#getClientName), null when not known
     */
    fun onFormatInfo(video: Video, formatInfo: MediaItemFormatInfo, @Nullable client: String?) {
        if (!Helpers.equals(mVideoId, video.videoId)) {
            reset(video.videoId)
        }

        mIsLoadPending = false
        mIsLoaded = false
        // This load takes the ones found, if any (see below)
        mIsReloadDue = false

        // Put in by a load before (the format info cached is fetched again, see FormatInfoWrapper): looked at as its client gave it
        if (mFound != null && formatInfo.getSubtitles() === mFound) {
            formatInfo.setSubtitles(null)
        }

        if (!isLookupNeeded(formatInfo, client)) {
            // Its client's answer has them (e.g. VISIONOS's own), or there's no video to show them with
            RxHelper.disposeActions(mLookupAction)
            mBusyState.setBusy(false)
            return
        }

        if (mFound != null && !isFresh(mFoundMs, SystemClock.elapsedRealtime())) {
            mFound = null
        }

        val found = mFound

        if (found != null) {
            if (found.isNotEmpty()) {
                formatInfo.setSubtitles(found)
                mIsLoadPending = true
            }

            mBusyState.setBusy(mIsLoadPending)
            return
        }

        // Before it's asked: an answer that's there at once (e.g. cached) turns it off
        mBusyState.setBusy(true)

        // Still asking (e.g. the error fixer reloaded the video meanwhile): its answer serves this load
        if (!RxHelper.isAnyActionRunning(mLookupAction)) {
            lookUp(video.videoId)
        }
    }

    override fun onNewVideo(item: Video?) {
        if (item == null) {
            return
        }

        // Another video: the spinner isn't left on in its lists till its formats come
        if (!Helpers.equals(item.videoId, mVideoId)) {
            reset(null)
            return
        }

        // The same video loaded again (e.g. the error fixer's reload): subtitles found meanwhile are its load's (see onFormatInfo),
        // not a reload of their own
        mIsLoaded = false
    }

    override fun onVideoLoaded(item: Video?) {
        if (item == null || !Helpers.equals(item.videoId, mVideoId)) {
            return
        }

        mIsLoaded = true

        if (mIsReloadDue) {
            mIsReloadDue = false

            if (!reloadVideo()) {
                mBusyState.setBusy(false)
            }

            return
        }

        if (!mIsLoadPending) {
            return
        }

        mIsLoadPending = false
        mBusyState.setBusy(false)
        notifySubtitlesFound()
    }

    override fun onEngineReleased() {
        // The video's next load asks again, unless they're known by then
        RxHelper.disposeActions(mLookupAction)
        mIsLoadPending = false
        mIsLoaded = false
        mIsReloadDue = false
        mBusyState.setBusy(false)
    }

    private fun lookUp(videoId: String?) {
        Log.d(TAG, String.format("%s: no captions in the answer, asking %s", videoId, SUBTITLES_CLIENT_NAME))

        mLookupAction = getSubtitlesObserve(videoId)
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
    private fun onLookupDone(videoId: String?, @Nullable subtitles: List<MediaSubtitle>?) {
        if (!Helpers.equals(videoId, mVideoId)) {
            return
        }

        if (subtitles == null) {
            mBusyState.setBusy(false)
            return
        }

        mFound = subtitles
        mFoundMs = SystemClock.elapsedRealtime()
        Log.d(TAG, String.format("%s: %s subtitles from %s", videoId, subtitles.size, SUBTITLES_CLIENT_NAME))

        if (subtitles.isEmpty()) {
            mBusyState.setBusy(false)
            return
        }

        // The player has the tracks of the source it opened: one with them is opened where the video is (see onFormatInfo), once
        // the load running has its position
        if (!mIsLoaded) {
            mIsReloadDue = true
        } else if (!reloadVideo()) {
            mBusyState.setBusy(false)
        }
    }

    /**
     * VISIONOS's subtitles of the video (see MediaItemService#getSubtitlesObserve)
     */
    @VisibleForTesting
    protected open fun getSubtitlesObserve(videoId: String?): Observable<List<MediaSubtitle>> =
        getMediaItemService().getSubtitlesObserve(videoId)

    /**
     * The video loaded again, with the subtitles found (see onFormatInfo)
     *
     * @return false when there's no player to load it
     */
    @VisibleForTesting
    protected open fun reloadVideo(): Boolean {
        val loader = getController(VideoLoaderController::class.java)

        if (loader == null || getPlayer() == null) {
            return false
        }

        loader.reloadVideo(0, VideoStart.REASON_SUBTITLES_FOUND)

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

    private fun reset(@Nullable videoId: String?) {
        RxHelper.disposeActions(mLookupAction)
        mVideoId = videoId
        mFound = null
        mFoundMs = 0
        mIsLoadPending = false
        mIsLoaded = false
        mIsReloadDue = false
        mBusyState.setBusy(false)
    }

    companion object {
        private val TAG = SubtitlesLookupController::class.java.simpleName

        /**
         * VideoInfoService#SUBTITLES_CLIENT's name. Read from its Java field: the type of the field (AppClient) is internal to the
         * media module, so Kotlin outside it can't name it.
         */
        private val SUBTITLES_CLIENT_NAME: String =
            (VideoInfoService::class.java.getField("SUBTITLES_CLIENT").get(null) as Enum<*>).name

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
        @JvmStatic
        fun isLookupNeeded(formatInfo: MediaItemFormatInfo, @Nullable client: String?): Boolean =
            formatInfo.getSubtitles() == null && !formatInfo.isUnplayable() && !formatInfo.isLive() &&
                    (formatInfo.containsSabrFormats() || formatInfo.containsDashFormats()) &&
                    SUBTITLES_CLIENT_NAME != client

        /**
         * @param foundMs when they came, elapsed realtime
         */
        @VisibleForTesting
        @JvmStatic
        fun isFresh(foundMs: Long, nowMs: Long): Boolean = nowMs - foundMs < FOUND_MAX_AGE_MS
    }
}
