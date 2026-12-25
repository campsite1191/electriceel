package com.campsite1191.cove.playback.models.controllers

import android.util.Log
import androidx.annotation.NonNull
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.SponsorBlockData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapConcat
import kotlin.properties.Delegates

class SponsorBlockController : BasePlayerController() {
    @get:JvmName("mediaItemServiceField")
    override var mediaItemService: MediaItemService by Delegates.notNull()
    private var activeSegments: MutableList<SponsorSegment>? = null
    private var lastSkipPosMs = 0L
    private var segmentsAction: Job? = null
    private var videoIdValue: String? = null

    class SegmentAction {
        var segmentCategory: String? = null

        var actionType: Int = 0

        override fun toString(): String = String.format("%s,%s", segmentCategory, actionType)

        companion object {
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

            fun from(name: String?, action: Int): SegmentAction {
                val blockedSegment = SegmentAction()
                blockedSegment.segmentCategory = name
                blockedSegment.actionType = action

                return blockedSegment
            }
        }
    }

    override fun onInit() {
        val service = YouTubeServiceManager.instance
        mediaItemService = service.mediaItemService
    }

    override fun onNewVideo(item: Video?) {
        playerProp?.updateSeekBarSegments(null) // reset colors
    }

    override fun onVideoLoaded(item: Video?) {
        disposeActions()

        if (playerProp == null) {
            return
        }

        updateSponsorSegmentsAndWatch(item)
    }

    override fun onEngineReleased() {
        disposeActions()
    }

    private fun updateSponsorSegmentsAndWatch(item: Video?) {
        if (item == null || item.videoId == null || item.isLive || sponsorBlockData.enabledCategories.isEmpty()) {
            activeSegments = null
            return
        }

        videoIdValue = item.videoId

        // NOTE: SponsorBlock (when happened java.net.SocketTimeoutException) could block whole application with Dispatchers.IO
        // Because Dispatchers.IO reuses blocked threads: https://github.com/ReactiveX/RxJava/issues/6542
        segmentsAction = mediaItemService.getSponsorSegmentsObserve(item.videoId, sponsorBlockData.enabledCategories)
            .flatMapConcat { startSponsorWatcher(it) }
            .subscribe(
                { skipSegment(it) },
                { error -> Log.d(TAG, String.format("It's ok. Nothing to block in this video. Error msg: %s", error.message)) }
            )
    }

    private fun startSponsorWatcher(segments: List<SponsorSegment>?): Flow<Long> {
        if (playerProp == null || segments == null || segments.isEmpty()) {
            activeSegments = null
            return emptyFlow()
        }

        activeSegments = ArrayList(segments)

        if (sponsorBlockData.isColorMarkersEnabled) {
            playerProp?.updateSeekBarSegments(toSeekBarSegments(segments))
        }
        return if (sponsorBlockData.isActionsEnabled) {
            // A skip to the end may end the video sooner: when the next one's formats are fetched (see #getSkipToEndStartMs). Once the
            // watch below runs.
            Utils.post { onSkipsChanged() }
            // Warn. Try to not access player object here.
            // Or you'll get "Player is accessed on the wrong thread" error.
            Coroutines.interval(POLL_INTERVAL_MS, TimeUnit.MILLISECONDS)
        } else {
            emptyFlow()
        }
    }

    /**
     * Where a skip the app makes by itself (SKIP_ONLY, SKIP_WITH_TOAST) that runs to the video's end begins: the video ends there for what
     * plays next (see VideoLoaderController#prefetchNextIfNeeded). -1 for none, and when the segments aren't watched.
     */
    val skipToEndStartMs: Long get() {
        val segments = activeSegments
        val player = playerProp
        val video = videoProp

        if (segments == null || player == null || video == null || !Helpers.equals(videoIdValue, video.videoId) ||
            !Coroutines.isAnyActionRunning(segmentsAction)
        ) {
            return -1
        }

        val durationMs = player.durationMsValue

        if (durationMs <= 0) {
            return -1
        }

        val all = ArrayList(segments)
        var first: SponsorSegment? = null

        for (segment in all) {
            if (isAutoSkip(segment) && segment.endMs >= durationMs - SKIP_TO_END_SLACK_MS &&
                (first == null || segment.startMs < requireNotNull(first).startMs)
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
        val action = sponsorBlockData.getAction(segment.category)

        return action == SponsorBlockData.ACTION_SKIP_ONLY || action == SponsorBlockData.ACTION_SKIP_WITH_TOAST
    }

    private fun onSkipsChanged() {
        getController(VideoLoaderController::class.java)?.onVideoEndChanged()
    }

    private fun disposeActions() {
        Coroutines.disposeActions(segmentsAction)

        // Note, removes all segments at once
        // getPlayer().setSeekBarSegments(null); // reset colors

        // Reset previously found segment (fix no dialog popup)
        lastSkipPosMs = 0
    }

    private fun skipSegment(interval: Long) {
        val segments = activeSegments
        val video = videoProp

        if (segments == null || segments.isEmpty() || video == null || !Helpers.equals(videoIdValue, video.videoId)) {
            disposeActions()
            return
        }

        val player = playerProp ?: return

        // Fix looping messages at the end of the video (playback mode: pause at the end of the video)
        if (!player.isPlaying()) {
            return
        }

        val positionMs = player.positionMsValue

        val foundSegments = findMatchedSegments(positionMs, segments)

        applyActions(foundSegments)

        // Skip each segment only once
        if (foundSegments != null && sponsorBlockData.isDontSkipSegmentAgainEnabled()) {
            segments.removeAll(foundSegments)
        }
    }

    private fun isPositionInsideSegment(positionMs: Long, segment: SponsorSegment): Boolean {
        // NOTE: in case of using Player.setSeekParameters (inaccurate seeking) increase sponsor segment window
        // int seekShift = 1_000;
        // return positionMs >= (segment.getStartMs() - seekShift) && positionMs <= (segment.getEndMs() + seekShift);

        val speed = playerProp?.speedValue ?: return false
        val windowSizeMs = (2_000 * speed).toLong()
        return positionMs >= segment.startMs && positionMs <= Math.min(segment.startMs + windowSizeMs, segment.endMs)
    }

    private fun simpleSkip(skipPosMs: Long) {
        if (lastSkipPosMs == skipPosMs) {
            return
        }

        updatePositionMs(skipPosMs)
        closeTransparentDialog()
    }

    private fun messageSkip(skipPosMs: Long, category: String?) {
        if (lastSkipPosMs == skipPosMs) {
            return
        }

        MessageHelpers.showMessage(
            contextValue,
            String.format(
                "%s: %s",
                contextValue?.getString(R.string.content_block_provider),
                contextValue?.getString(R.string.msg_skipping_segment, category)
            )
        )
        updatePositionMs(skipPosMs)
        closeTransparentDialog()
    }

    private fun confirmSkip(skipPosMs: Long, category: String?) {
        if (lastSkipPosMs == skipPosMs) {
            return
        }

        val context = contextValue ?: return
        val player = playerProp ?: return
        val dialogPresenter = AppDialogEntryPoint.from(context)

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
            updatePositionMs(skipPosMs)
        }

        dialogPresenter.appendSingleButton(acceptOption)
        dialogPresenter.updateCloseTimeoutMs(((skipPosMs - player.positionMsValue) * player.speedValue).toLong())

        dialogPresenter.enableTransparent(true)
        dialogPresenter.enableOverlay(true)
        dialogPresenter.enableExpandable(false)
        dialogPresenter.updateId(CONTENT_BLOCK_ID)
        dialogPresenter.showDialog(context.getString(R.string.content_block_provider))
    }

    private fun toSeekBarSegments(segments: List<SponsorSegment>?): List<SeekBarSegment>? {
        if (segments == null) {
            return null
        }

        val result = ArrayList<SeekBarSegment>()
        val player = playerProp ?: return null
        val context = contextValue ?: return null
        val durationMs = player.durationMsValue

        for (sponsorSegment in segments) {
            if (!sponsorBlockData.isColorMarkerEnabled(sponsorSegment.category)) {
                continue
            }

            val seekBarSegment = SeekBarSegment()
            val startRatio = sponsorSegment.startMs.toFloat() / durationMs // Range: [0, 1]
            val endRatio = sponsorSegment.endMs.toFloat() / durationMs // Range: [0, 1]
            seekBarSegment.startProgress = startRatio
            seekBarSegment.endProgress = endRatio
            seekBarSegment.color = ContextCompat.getColor(context, sponsorBlockData.getColorRes(sponsorSegment.category))
            result.add(seekBarSegment)
        }

        return result
    }

    /**
     * Sponsor block fix. Position may exceed real media length.
     */
    private fun updatePositionMs(positionMs: Long) {
        val durationMs = playerProp?.durationMsValue ?: return

        // Sponsor block fix. Position may exceed real media length.
        playerProp?.updatePositionMs(Math.min(positionMs, durationMs))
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
            val action = sponsorBlockData.getAction(segment.category)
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
        val player = playerProp

        if (player == null || foundSegments == null) {
            lastSkipPosMs = 0
            return
        }

        val lastSegment = foundSegments[foundSegments.size - 1]

        val resId = sponsorBlockData.getLocalizedRes(lastSegment.category)
        val skipMessage = if (resId != null) contextValue?.getString(resId) else lastSegment.category

        val type = sponsorBlockData.getAction(lastSegment.category)

        val skipPosMs = lastSegment.endMs
        // Fix infinite skip loop by ignoring short segments. TextureView has a seek bug.
        val skipDurationMs = Math.min(skipPosMs, player.durationMsValue) - player.positionMsValue
        val isDurationIgnored = (skipDurationMs < 10_000 && playerTweaksData.isTextureViewEnabled) ||
            (skipDurationMs < sponsorBlockData.ignoredDurationMs)

        if (!isDurationIgnored) {
            if (type == SponsorBlockData.ACTION_SKIP_ONLY || isEmbedPlayer()) {
                simpleSkip(skipPosMs)
            } else if (type == SponsorBlockData.ACTION_SKIP_WITH_TOAST) {
                messageSkip(skipPosMs, skipMessage)
            } else if (type == SponsorBlockData.ACTION_SHOW_DIALOG) {
                confirmSkip(skipPosMs, skipMessage)
            }
        }

        lastSkipPosMs = skipPosMs
    }

    private fun closeTransparentDialog() {
        val dialogPresenter = AppDialogEntryPoint.from(contextValue)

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
