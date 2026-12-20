package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import android.util.Log
import androidx.annotation.NonNull
import androidx.core.content.ContextCompat
import com.campsite1191.cove.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SponsorBlockData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import java.util.concurrent.TimeUnit

class SponsorBlockController : BasePlayerController() {
    private lateinit var mMediaItemService: MediaItemService
    private var mActiveSegments: MutableList<SponsorSegment>? = null
    private var mLastSkipPosMs = 0L
    private var mSegmentsAction: Disposable? = null
    private var mVideoId: String? = null

    class SegmentAction {
        @JvmField
        var segmentCategory: String? = null

        @JvmField
        var actionType: Int = 0

        @NonNull
        override fun toString(): String = String.format("%s,%s", segmentCategory, actionType)

        companion object {
            @JvmStatic
            fun from(spec: String?): SegmentAction? {
                if (spec == null) {
                    return null
                }

                val split = spec.split(",")

                if (split.size != 2) {
                    return null
                }

                val name = Helpers.parseStr(split[0])
                val action = Helpers.parseInt(split[1])

                return from(name, action)
            }

            @JvmStatic
            fun from(name: String?, action: Int): SegmentAction {
                val blockedSegment = SegmentAction()
                blockedSegment.segmentCategory = name
                blockedSegment.actionType = action

                return blockedSegment
            }
        }
    }

    override fun onInit() {
        val service = YouTubeServiceManager.instance()
        mMediaItemService = service.getMediaItemService()
    }

    override fun onNewVideo(item: Video?) {
        getPlayer()?.setSeekBarSegments(null) // reset colors
    }

    override fun onVideoLoaded(item: Video?) {
        disposeActions()

        if (getPlayer() == null) {
            return
        }

        updateSponsorSegmentsAndWatch(item)
    }

    override fun onEngineReleased() {
        disposeActions()
    }

    private fun updateSponsorSegmentsAndWatch(item: Video?) {
        if (item == null || item.videoId == null || item.isLive || getSponsorBlockData().enabledCategories.isEmpty()) {
            mActiveSegments = null
            return
        }

        mVideoId = item.videoId

        // NOTE: SponsorBlock (when happened java.net.SocketTimeoutException) could block whole application with Schedulers.io()
        // Because Schedulers.io() reuses blocked threads in RxJava 2: https://github.com/ReactiveX/RxJava/issues/6542
        mSegmentsAction = mMediaItemService.getSponsorSegmentsObserve(item.videoId, getSponsorBlockData().enabledCategories)
            .flatMap { startSponsorWatcher(it) }
            .subscribe(
                { skipSegment(it) },
                { error -> Log.d(TAG, String.format("It's ok. Nothing to block in this video. Error msg: %s", error.message)) }
            )
    }

    private fun startSponsorWatcher(segments: List<SponsorSegment>?): Observable<Long> {
        if (getPlayer() == null || segments == null || segments.isEmpty()) {
            mActiveSegments = null
            return Observable.empty()
        }

        mActiveSegments = ArrayList(segments)

        if (getSponsorBlockData().isColorMarkersEnabled) {
            getPlayer()?.setSeekBarSegments(toSeekBarSegments(segments))
        }
        return if (getSponsorBlockData().isActionsEnabled) {
            // A skip to the end may end the video sooner: when the next one's formats are fetched (see #getSkipToEndStartMs). Once the
            // watch below runs.
            Utils.post { onSkipsChanged() }
            // Warn. Try to not access player object here.
            // Or you'll get "Player is accessed on the wrong thread" error.
            RxHelper.interval(POLL_INTERVAL_MS, TimeUnit.MILLISECONDS)
        } else {
            Observable.empty()
        }
    }

    /**
     * Where a skip the app makes by itself (SKIP_ONLY, SKIP_WITH_TOAST) that runs to the video's end begins: the video ends there for what
     * plays next (see VideoLoaderController#prefetchNextIfNeeded). -1 for none, and when the segments aren't watched.
     */
    fun getSkipToEndStartMs(): Long {
        val segments = mActiveSegments
        val player = getPlayer()
        val video = getVideo()

        if (segments == null || player == null || video == null || !Helpers.equals(mVideoId, video.videoId) ||
            !RxHelper.isAnyActionRunning(mSegmentsAction)
        ) {
            return -1
        }

        val durationMs = player.getDurationMs()

        if (durationMs <= 0) {
            return -1
        }

        val all = ArrayList(segments)
        var first: SponsorSegment? = null

        for (segment in all) {
            if (isAutoSkip(segment) && segment.endMs >= durationMs - SKIP_TO_END_SLACK_MS &&
                (first == null || segment.startMs < first!!.startMs)
            ) {
                first = segment
            }
        }

        // The segments a skip goes on from into it, one after another (see #findMatchedSegments): the skip begins at the first of them.
        // On the emulator, XkELKJA4qpA's self-promo at 14:24.9 went on into its outro at 14:40.9, 2.4 s after it, in one skip to the end.
        var isChained = first != null
        while (isChained) {
            isChained = false
            val current = first ?: break

            for (segment in all) {
                if (isAutoSkip(segment) && segment.startMs < current.startMs &&
                    isPositionInsideSegment(segment.endMs + CHAIN_GAP_MS, current)
                ) {
                    first = segment
                    isChained = true
                    break
                }
            }
        }

        return first?.startMs ?: -1
    }

    /**
     * The app skips the segment by itself (SKIP_ONLY, SKIP_WITH_TOAST)
     */
    private fun isAutoSkip(segment: SponsorSegment): Boolean {
        val action = getSponsorBlockData().getAction(segment.category)

        return action == SponsorBlockData.ACTION_SKIP_ONLY || action == SponsorBlockData.ACTION_SKIP_WITH_TOAST
    }

    private fun onSkipsChanged() {
        getController(VideoLoaderController::class.java)?.onVideoEndChanged()
    }

    private fun disposeActions() {
        RxHelper.disposeActions(mSegmentsAction)

        // Note, removes all segments at once
        //getPlayer().setSeekBarSegments(null); // reset colors

        // Reset previously found segment (fix no dialog popup)
        mLastSkipPosMs = 0
    }

    private fun skipSegment(interval: Long) {
        val segments = mActiveSegments
        val video = getVideo()

        if (segments == null || segments.isEmpty() || video == null || !Helpers.equals(mVideoId, video.videoId)) {
            disposeActions()
            return
        }

        val player = getPlayer() ?: return

        // Fix looping messages at the end of the video (playback mode: pause at the end of the video)
        if (!player.isPlaying()) {
            return
        }

        val positionMs = player.getPositionMs()

        val foundSegments = findMatchedSegments(positionMs, segments)

        applyActions(foundSegments)

        // Skip each segment only once
        if (foundSegments != null && getSponsorBlockData().isDontSkipSegmentAgainEnabled()) {
            segments.removeAll(foundSegments)
        }
    }

    private fun isPositionInsideSegment(positionMs: Long, segment: SponsorSegment): Boolean {
        // NOTE: in case of using Player.setSeekParameters (inaccurate seeking) increase sponsor segment window
        // int seekShift = 1_000;
        // return positionMs >= (segment.getStartMs() - seekShift) && positionMs <= (segment.getEndMs() + seekShift);

        val speed = getPlayer()?.getSpeed() ?: return false
        val windowSizeMs = (2_000 * speed).toLong()
        return positionMs >= segment.startMs && positionMs <= Math.min(segment.startMs + windowSizeMs, segment.endMs)
    }

    private fun simpleSkip(skipPosMs: Long) {
        if (mLastSkipPosMs == skipPosMs) {
            return
        }

        setPositionMs(skipPosMs)
        closeTransparentDialog()
    }

    private fun messageSkip(skipPosMs: Long, category: String?) {
        if (mLastSkipPosMs == skipPosMs) {
            return
        }

        MessageHelpers.showMessage(
            getContext(),
            String.format(
                "%s: %s",
                getContext()?.getString(R.string.content_block_provider),
                getContext()?.getString(R.string.msg_skipping_segment, category)
            )
        )
        setPositionMs(skipPosMs)
        closeTransparentDialog()
    }

    private fun confirmSkip(skipPosMs: Long, category: String?) {
        if (mLastSkipPosMs == skipPosMs) {
            return
        }

        val context = getContext() ?: return
        val player = getPlayer() ?: return
        val dialogPresenter = AppDialogPresenter.instance(context)

        if (dialogPresenter.isDialogShown() || player.isSuggestionsShown()) {
            // Another dialog is opened. Don't distract a user.
            return
        }

        player.showControls(false)

        val acceptOption: OptionItem = UiOptionItem.from(
            context.getString(R.string.confirm_segment_skip, category)
        ) {
            // return to previous dialog or close if no other dialogs in stack
            dialogPresenter.goBack()
            setPositionMs(skipPosMs)
        }

        dialogPresenter.appendSingleButton(acceptOption)
        dialogPresenter.setCloseTimeoutMs(((skipPosMs - player.getPositionMs()) * player.getSpeed()).toLong())

        dialogPresenter.enableTransparent(true)
        dialogPresenter.enableOverlay(true)
        dialogPresenter.enableExpandable(false)
        dialogPresenter.setId(CONTENT_BLOCK_ID)
        dialogPresenter.showDialog(context.getString(R.string.content_block_provider))
    }

    private fun toSeekBarSegments(segments: List<SponsorSegment>?): List<SeekBarSegment>? {
        if (segments == null) {
            return null
        }

        val result = ArrayList<SeekBarSegment>()
        val player = getPlayer() ?: return null
        val context = getContext() ?: return null
        val durationMs = player.getDurationMs()

        for (sponsorSegment in segments) {
            if (!getSponsorBlockData().isColorMarkerEnabled(sponsorSegment.category)) {
                continue
            }

            val seekBarSegment = SeekBarSegment()
            val startRatio = sponsorSegment.startMs.toFloat() / durationMs // Range: [0, 1]
            val endRatio = sponsorSegment.endMs.toFloat() / durationMs // Range: [0, 1]
            seekBarSegment.startProgress = startRatio
            seekBarSegment.endProgress = endRatio
            seekBarSegment.color = ContextCompat.getColor(context, getSponsorBlockData().getColorRes(sponsorSegment.category))
            result.add(seekBarSegment)
        }

        return result
    }

    /**
     * Sponsor block fix. Position may exceed real media length.
     */
    private fun setPositionMs(positionMs: Long) {
        val durationMs = getPlayer()?.getDurationMs() ?: return

        // Sponsor block fix. Position may exceed real media length.
        getPlayer()?.setPositionMs(Math.min(positionMs, durationMs))
    }

    /**
     * Matches only the beginning of the segment
     */
    private fun findMatchedSegments(positionMs: Long, segments: List<SponsorSegment>?): MutableList<SponsorSegment>? {
        if (segments == null) {
            return null
        }

        var foundSegment: MutableList<SponsorSegment>? = null

        for (segment in segments) {
            val action = getSponsorBlockData().getAction(segment.category)
            val isSkipAction = action == SponsorBlockData.ACTION_SKIP_ONLY ||
                    action == SponsorBlockData.ACTION_SKIP_WITH_TOAST
            if (foundSegment == null) {
                if (isPositionInsideSegment(positionMs, segment)) {
                    foundSegment = ArrayList()
                    foundSegment.add(segment)

                    // Action grouping aren't supported for dialogs
                    if (!isSkipAction) {
                        break
                    }
                }
            } else {
                val lastSegment = foundSegment[foundSegment.size - 1]
                if (isSkipAction && isPositionInsideSegment(lastSegment.endMs + CHAIN_GAP_MS, segment)) {
                    foundSegment.add(segment)
                }
            }
        }

        return foundSegment
    }

    private fun applyActions(foundSegments: List<SponsorSegment>?) {
        val player = getPlayer()

        if (player == null || foundSegments == null) {
            mLastSkipPosMs = 0
            return
        }

        val lastSegment = foundSegments[foundSegments.size - 1]

        val resId = getSponsorBlockData().getLocalizedRes(lastSegment.category)
        val skipMessage = if (resId != null) getContext()?.getString(resId) else lastSegment.category

        val type = getSponsorBlockData().getAction(lastSegment.category)

        val skipPosMs = lastSegment.endMs
        // Fix infinite skip loop by ignoring short segments. TextureView has a seek bug.
        val skipDurationMs = Math.min(skipPosMs, player.getDurationMs()) - player.getPositionMs()
        val isDurationIgnored = (skipDurationMs < 10_000 && getPlayerTweaksData().isTextureViewEnabled) ||
                (skipDurationMs < getSponsorBlockData().getIgnoredDurationMs())

        if (!isDurationIgnored) {
            if (type == SponsorBlockData.ACTION_SKIP_ONLY || isEmbedPlayer()) {
                simpleSkip(skipPosMs)
            } else if (type == SponsorBlockData.ACTION_SKIP_WITH_TOAST) {
                messageSkip(skipPosMs, skipMessage)
            } else if (type == SponsorBlockData.ACTION_SHOW_DIALOG) {
                confirmSkip(skipPosMs, skipMessage)
            }
        }

        mLastSkipPosMs = skipPosMs
    }

    private fun closeTransparentDialog() {
        val dialogPresenter = AppDialogPresenter.instance(getContext())

        if (dialogPresenter.isDialogShown() && dialogPresenter.id == CONTENT_BLOCK_ID) {
            dialogPresenter.closeDialog()
        }
    }

    companion object {
        private val TAG = SponsorBlockController::class.java.simpleName
        private const val POLL_INTERVAL_MS = 1_000L
        private const val CONTENT_BLOCK_ID = 144

        /**
         * A segment that ends this near the video's end runs to it (see #getSkipToEndStartMs)
         */
        private const val SKIP_TO_END_SLACK_MS = 2_000L

        /**
         * A skip goes on through the next segment when it begins this soon after the skip's end (see #findMatchedSegments)
         */
        private const val CHAIN_GAP_MS = 3_000L
    }
}
