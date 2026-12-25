package com.campsite1191.cove.playback.models.controllers

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.playback.autoframerate.internal.DisplaySyncHelper.AutoFrameRateListener
import com.campsite1191.cove.playback.autoframerate.internal.UhdHelper
import com.campsite1191.cove.playback.exoplayer.other.FrameRateMeter
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.util.TvQuickActions
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers

open class AutoFrameRateController :
    BasePlayerController(),
    AutoFrameRateListener {
    private var autoFrameRateHelperValue: AutoFrameRateHelper? = null
    private val modeSyncManager: ModeSyncManager
    private val applyAfrValue: Runnable = { applyAfr() }
    private val onFrameRateMeasuredValue: Runnable = { onFrameRateMeasured() }
    private val checkSystemSwitchValue: Runnable = { checkSystemSwitch() }
    private val checkTrack: Runnable = {
        val player = playerProp
        if (player != null) {
            onTrackChanged(player.videoFormatValue)
        }
    }

    /**
     * The display's mode for the video, worked out at its load, which the system may switch to for the surface's frame rate (seamless,
     * e.g. HDMI QMS) before the AFR is applied (see checkSystemSwitch): null for none
     */
    @Nullable
    private var systemSwitchMode: Mode? = null

    /**
     * The video's track changed while held or paused, or during a switch (see onTrackChanged): looked at again once let go
     */
    private var isTrackCheckPending = false

    /**
     * The hold for a switch timed out while the switch went on (see countModeSwitch): counted as not reported once it ends unreported
     */
    private var isUnconfirmedPending = false

    /**
     * The AFR was on when last applied (see applyAfr): turned off since, the display is restored (see onViewResumed)
     */
    private var wasAfrEnabled = false

    /**
     * The AFR waits for the video's frame rate timed till then at most (see SystemClock#uptimeMillis)
     */
    private var frameRateWaitEndMs = 0L

    /**
     * The AFR is applied once the video's frame rate is timed (see isFrameRateAwaited)
     */
    private var isFrameRateAwaitedValue = false

    /**
     * The video's frame rate was timed while held or paused (see onFrameRateMeasured): looked at again once let go (see
     * checkFrameRateAgain)
     */
    private var isFrameRateCheckPending = false
    private val applyAfrStopValue: Runnable = { applyAfrStop() }
    private var isPlay = false

    /**
     * The playback was blocked for the pause chosen by the user (see savePlayback, maybePausePlayback): restorePlayback undoes it
     */
    private var isPlayBlocked = false
    private var isHeld = false

    /**
     * A frame rate hint other than none was given to the player, and not cleared since (see updateFrameRateHint)
     */
    private var isFrameRateHintSentValue = false

    /**
     * The mode the app last asked the display for, till it's reported (see onModeEnd)
     */
    @Nullable
    private var requestedModeValue: Mode? = null

    /**
     * Android said the switch to mRequestedMode is seamless (see onModeStart)
     */
    private var isRequestedSeamless = false

    /**
     * Since when the playback is held (elapsed realtime, see holdPlayback)
     */
    private var heldSinceMs = 0L
    private var isHeldPlay = false

    /**
     * The display mode will switch for the video loaded (see isModeSwitchComing), worked out once as it loads
     */
    private var isSwitchComing = false

    /**
     * The mode the display switched to for the video (see onModeEnd), null if none: a cancel while it's in it doesn't undo it on the
     * overlay (see onModeCancel)
     */
    private var switchedMode: Mode? = null

    /**
     * The video is loaded (see onVideoLoaded): its format is the one played, not the previous video's (see onPlayerShown)
     */
    private var isVideoLoaded = false

    /**
     * The AFR is skipped for the video's frame rate, or the refresh rate it would have (see getFrameRateSkipped,
     * getRefreshRateSkipped), worked out with the display's modes read (see updateHintAndBackend)
     */
    private var rateSkipped: String? = null
    private val releasePlaybackValue: Runnable = { releasePlayback(MODE_SWITCH_TIMED_OUT) }

    /**
     * How the hold ends after its margin (see mReleasePlaybackAfterMargin): the switch reported, or made by the system
     */
    private var marginReleaseHow: String = MODE_SWITCH_REPORTED
    private val releasePlaybackAfterMargin: Runnable = { releasePlayback(marginReleaseHow) }
    private var stateControllerValue: VideoStateController? = null
    private var hQDialogController: HQDialogController? = null
    private val playbackResumeHandler: Runnable = {
        if (playerProp != null) {
            restorePlayback("pause over")
        }
    }

    init {
        modeSyncManager = ModeSyncManager.instance
    }

    /**
     * The app's helper, made when first needed: a subclass is built before its context is set (see setAltContext), and the helper
     * is a singleton of the app graph.
     */
    private val autoFrameRateHelper: AutoFrameRateHelper get() {
        var helper = autoFrameRateHelperValue

        if (helper == null) {
            helper = AutoFrameRateHelperEntryPoint.from(checkNotNull(contextValue) { "No context" })
            helper.updateListener(this)
            autoFrameRateHelperValue = helper
        }

        return helper
    }

    override fun onInit() {
        // The display left in the last video's mode (see keepOrClearMode) is not the original: the one before stays. FIX: with the AFR
        // on only: with it off the display was read, and the boot resolution written, at each player start. Saved once it's turned
        // on, before its first switch (see applyAfr).
        if (playerData.isAfrEnabled &&
            (!modeSyncManager.isKeepingMode() || autoFrameRateHelper.originalModeValue == null)
        ) {
            autoFrameRateHelper.saveOriginalState(activity)
        }
        FrameRateMeter.updateOnMeasured(onFrameRateMeasuredValue)
        stateControllerValue = getController(VideoStateController::class.java)
        hQDialogController = getController(HQDialogController::class.java)
    }

    override fun onViewResumed() {
        syncSettings()
        addUiOptions()

        // FIX: the AFR turned off elsewhere (e.g. in the settings) while the player was away: the display stayed in the video's mode,
        // and the surface told its frame rate on, till the next video. With the AFR off all along, nothing.
        if (isVideoLoaded && wasAfrEnabled && playerProp != null && !playerData.isAfrEnabled) {
            applyAfr()
        }

        onPlayerShown()
    }

    /**
     * The AFR's settings, from the user's (see PlayerData): no call to the system
     */
    private fun syncSettings() {
        autoFrameRateHelper.updateFpsCorrectionEnabled(playerData.isAfrFpsCorrectionEnabled)
        autoFrameRateHelper.updateResolutionSwitchEnabled(playerData.isAfrResSwitchEnabled, false)
        autoFrameRateHelper.updateDoubleRefreshRateEnabled(playerData.isDoubleRefreshRateEnabled)
        autoFrameRateHelper.updateSkip24RateEnabled(playerData.isSkip24RateEnabled)
        autoFrameRateHelper.updateSkippedRefreshRates(playerData.afrSkipRefreshRates)
    }

    /**
     * FIX: the player shown again (back from Home with background playback, or out of PIP) in another mode than the video's: Android
     * switches the display for it, as its window still asks for the mode, e.g. one not made while it was hidden (see
     * DisplaySyncHelper#onModeChanged). The video played on into the blank screen, and the overlay said the switch failed. It's held
     * for and told as at a video's load (see onVideoLoaded). Nothing when the display is in the video's mode (e.g. after a dialog).
     */
    fun onPlayerShown() {
        // FIX: the surface's frame rate cleared in PIP (see onPlayerHidden) is told again
        if (isVideoLoaded && playerProp != null && !isFrameRateHintSent() && isFrameRateTold()) {
            updateHintAndBackend()
        }

        if (!isVideoLoaded || playerProp == null || stateControllerValue == null || isHeld || isPlayBlocked || !isVideoModeMissing()) {
            return
        }

        Log.d(TAG, "Player shown in another mode than the video's: applying the AFR again")
        applyAfrAgain()
    }

    /**
     * FIX: the player went into PIP: Android doesn't switch the display for it (see isPlayerShown). A hold or pause for a switch kept the
     * PIP video still till its timeout (5 s), and the surface told the video's frame rate on: on Android 12+ a display that follows it
     * seamlessly did, under the Home screen. Let go, the switch called off and the frame rate cleared: applied again once it's shown full
     * screen (see onPlayerShown).
     */
    fun onPlayerHidden() {
        if (playerProp == null) {
            return
        }

        Utils.removeCallbacks(applyAfrValue)
        Utils.removeCallbacks(checkSystemSwitchValue)
        systemSwitchMode = null
        cancelPendingSwitch()
        requestedModeValue = null
        restorePlayback("player hidden")
        releasePlayback("player hidden")
        updateFrameRateHint(null)
    }

    /**
     * The AFR applied again for the video loaded, held for as at its load (see onVideoLoaded). A switch asked for before is asked for
     * again, with a wait of its own: it was taken for the one in progress, and its timeout, from when it was asked, could come before the
     * display switched, a switch failed then.
     */
    private fun applyAfrAgain() {
        cancelPendingSwitch()
        systemSwitchMode = null // not the load's
        isSwitchComing = true
        savePlayback()
        maybeHoldPlayback()
        applyAfrDelayed()
    }

    /**
     * The player's window is shown full screen: Android switches the display for it (see UhdHelper#isWindowShown). Not with background
     * playback after Home, nor in PIP.
     */
    @VisibleForTesting
    open fun isPlayerShown(): Boolean {
        val activity = activity

        return activity != null && UhdHelper.isWindowShown(activity.window)
    }

    /**
     * The app's AFR is on for the video, and the display isn't in its mode (see onPlayerShown)
     */
    @VisibleForTesting
    open fun isVideoModeMissing(): Boolean = isAppAfrActive() && autoFrameRateHelper.isModeSwitchNeeded(requireNotNull(playerProp).videoFormatValue)

    /**
     * FIX: a pause or hold of the previous video's (e.g. Next pressed during it) is let go before this one's restored play state (see
     * VideoStateController#restorePosition): the video stayed paused.
     */
    override fun onNewVideo(item: Video?) {
        dropPlaybackBlocks()
        isVideoLoaded = false
        rateSkipped = null
        // Asked for the previous video (see onPlayerShown): this one's asked for at its load (see onVideoLoaded)
        Utils.removeCallbacks(applyAfrValue)
        isFrameRateAwaitedValue = false
        isFrameRateCheckPending = false
        isTrackCheckPending = false
        Utils.removeCallbacks(checkSystemSwitchValue)
        systemSwitchMode = null

        // FIX: the previous video's switch, still pending, is no longer waited for: its late report ended this video's hold, and the
        // overlay told it for this video. This video asks for its own (see applyAfr). FIX: whether or not one is known as asked for: a
        // restore that went no further (e.g. no window, see restoreAfr) forgot the one in progress, whose late report ended the hold.
        cancelPendingSwitch()
        requestedModeValue = null
    }

    /**
     * Stops waiting for the switch in progress, without a callback (see AutoFrameRateHelper#cancelPendingSwitch)
     */
    @VisibleForTesting
    open fun cancelPendingSwitch() {
        isUnconfirmedPending = false // not known if the display would have reported it
        autoFrameRateHelper.cancelPendingSwitch()
    }

    override fun onVideoLoaded(item: Video?) {
        switchedMode = null
        frameRateWaitEndMs = SystemClock.uptimeMillis() + FRAME_RATE_WAIT_MS
        isFrameRateCheckPending = false
        isTrackCheckPending = false
        // FIX: the AFR daemon's stop for the engine released (see onEngineReleased) isn't sent once a video is loaded: it switched the
        // display back, and the start (see applyAfr) to the video's mode again
        Utils.removeCallbacks(applyAfrStopValue)
        // Before the first frame: a switch the system makes for the surface's frame rate is made before the video plays
        val targetMode = updateHintAndBackend()

        // A block left over without a new video (e.g. the same one loaded again): the play state the load skipped for it, and the
        // controls with it, are restored as it's let go (see VideoStateController#blockPlay)
        val isBlocked = isHeld || isPlayBlocked

        val stateController = stateControllerValue
        if (isBlocked && stateController != null) {
            // FIX: the play state the hold or pause saved: the player's pause event for it (see VideoStateController#onPause) took its
            // place, and the video loaded again stayed paused
            stateController.updatePlayEnabled(savedPlay)
        }

        isVideoLoaded = true
        // FIX: not with the player hidden (e.g. background playback after Home): Android doesn't switch the display for it, so each video
        // start was paused till the hold's timeout (5 s), and counted as a switch not reported, which cut the hold short after
        isSwitchComing = isPlayerShown() && isModeSwitchComing(targetMode)

        // FIX: keep the player's play blocks until maybeHoldPlayback() / updatePlayBlock() below: if a new block is taken,
        // the pending play state isn't restored between blocks; if none is taken, updatePlayBlock() lets go and restores the
        // reload's pending play state (see VideoStateController#blockPlay).
        endPlaybackBlocks()

        savePlayback()
        maybeHoldPlayback()
        updatePlayBlock() // neither taken again: let go

        // FIX: a switch the system makes for the surface's frame rate (seamless, e.g. HDMI QMS) is looked for till the AFR is applied:
        // the video was held half a second for one made at once, and it was told as no switch (see onModeCancel)
        Utils.removeCallbacks(checkSystemSwitchValue)
        systemSwitchMode = if (isSwitchComing && isFrameRateHintSent() && (isHeld || isPlayBlocked)) targetMode else null

        if (systemSwitchMode != null) {
            Utils.postDelayed(checkSystemSwitchValue, SYSTEM_SWITCH_CHECK_MS)
        }

        // Sometimes AFR is not working on activity startup. Trying to fix with delay.
        applyAfrDelayed()
        // applyAfr();
    }

    /**
     * The display is in the mode the system may switch to for the surface's frame rate (see mSystemSwitchMode): the AFR is applied
     * now, not once its delay is over (see applyAfrDelayed)
     */
    private fun checkSystemSwitch() {
        if (systemSwitchMode == null || (!isHeld && !isPlayBlocked) || playerProp == null) {
            return
        }

        if (UhdHelper.isSameMode(currentModeValue, systemSwitchMode)) {
            Log.d(TAG, "The system switched the display for the video: applying the AFR now")
            Utils.removeCallbacks(applyAfrValue)
            applyAfr()
        } else {
            Utils.postDelayed(checkSystemSwitchValue, SYSTEM_SWITCH_CHECK_MS)
        }
    }

    /**
     * The system switched the display to the video's mode for the surface's frame rate before the AFR was applied (see
     * mSystemSwitchMode)
     */
    private fun isSystemSwitchMade(): Boolean = systemSwitchMode != null && switchedMode == null && UhdHelper.isSameMode(currentModeValue, systemSwitchMode)

    /**
     * Told and let go as a switch reported (see onModeEnd), Android's own being seamless: the user's pause from it, and "Automatic" a
     * moment for the TV
     */
    private fun onSystemSwitchMade() {
        val mode = currentModeValue
        systemSwitchMode = null
        requestedModeValue = null
        keepOrClearMode(mode)
        switchedMode = mode

        if (isPlayBlocked) {
            maybePausePlayback()
        }

        if (isHeld && playerData.afrPauseMs == PlayerData.AFR_PAUSE_AUTO) {
            postReleaseAfterMargin(MODE_SWITCH_BY_SYSTEM)
            return
        }

        releasePlayback(MODE_SWITCH_BY_SYSTEM)
    }

    /**
     * "Automatic": the hold ends a moment after the switch, for the TV to show the new mode (see AUTO_PAUSE_MARGIN_MS)
     */
    private fun postReleaseAfterMargin(how: String) {
        Utils.removeCallbacks(releasePlaybackValue)
        Utils.removeCallbacks(releasePlaybackAfterMargin)
        marginReleaseHow = how
        Utils.postDelayed(releasePlaybackAfterMargin, AUTO_PAUSE_MARGIN_MS)
    }

    /**
     * The play state the hold or the pause saved (see holdPlayback, maybePausePlayback): the pause's, which saved the hold's if held
     */
    private val savedPlay: Boolean get() = if (isPlayBlocked) isPlay else isHeldPlay

    /**
     * FIX: played or paused by the user during a hold or pause for a switch: it's what plays once it's let go. A pause was played over.
     */
    override fun onPlayClicked() {
        onUserPlay(true)
    }

    override fun onPauseClicked() {
        onUserPlay(false)
    }

    private fun onUserPlay(play: Boolean) {
        if (isHeld) {
            isHeldPlay = play
        }

        if (isPlayBlocked) {
            isPlay = play
        }
    }

    /**
     * FIX: the player closed during a pause or hold: its block of the play state (see VideoStateController#blockPlay) was left till the
     * next video
     */
    override fun onFinish() {
        Utils.removeCallbacks(checkSystemSwitchValue)
        systemSwitchMode = null
        dropPlaybackBlocks()
    }

    /**
     * FIX: the video's track changed (e.g. Audio only turned off, or another quality picked) to one the display's mode doesn't show
     * evenly, and another mode does: the AFR is applied again. It was applied at the load only: Audio only turned off applied it with no
     * track yet, and the display stayed in its mode for the video. Not for one the mode shows evenly, e.g. 30 fps on 60 Hz: no switch
     * for it.
     */
    override fun onTrackChanged(track: FormatItem?) {
        if (track == null || track.type != FormatItem.TYPE_VIDEO || !isVideoLoaded || playerProp == null || stateControllerValue == null) {
            return
        }

        // Held or paused for a switch, or one going on: looked at once let go (see checkFrameRateAgain)
        if (isHeld || isPlayBlocked || requestedModeValue != null) {
            isTrackCheckPending = true
            return
        }

        if (!isPlayerShown() || !playerData.isAfrEnabled) {
            return
        }

        // The surface's frame rate and the overlay's backend for the track: e.g. cleared with Audio only on (see skipAfr)
        if (!isFrameRateHintSent()) {
            updateHintAndBackend()
        }

        if (!isAppAfrActive()) {
            return
        }

        val format = requireNotNull(playerProp).videoFormatValue
        val targetMode = getTargetMode(format)

        if (targetMode == null || targetMode == currentModeValue || isPlayedEvenly(format)) {
            return
        }

        Log.d(TAG, "Video track changed: applying the AFR again")
        applyAfrAgain()
    }

    /**
     * See AutoFrameRateHelper#getTargetMode
     */
    @Nullable
    @VisibleForTesting
    open fun getTargetMode(@Nullable format: FormatItem?): Mode? = autoFrameRateHelper.getTargetMode(format)

    /**
     * See AutoFrameRateHelper#isPlayedEvenly
     */
    @VisibleForTesting
    open fun isPlayedEvenly(@Nullable format: FormatItem?): Boolean = autoFrameRateHelper.isPlayedEvenly(format)

    override fun onModeStart(newMode: Mode, seamless: Boolean) {
        if (contextValue == null) {
            return
        }

        requestedModeValue = newMode
        isRequestedSeamless = seamless
        isUnconfirmedPending = false // the switch before wasn't seen to end: not known if the display would have reported it

        // A switch Android says is seamless (e.g. HDMI QMS) is held or paused for as well: Android says so when the display could make
        // it seamless, and one that doesn't (e.g. a rate out of its QMS range) goes blank all the same. Not held for, the video played
        // on unseen and its first second was lost (MiTV-AFMU0, 60 to 47.952 Hz). A switch that is seamless is reported at once.

        // Ugoos already displays this message on each mode switch
        @SuppressLint("StringFormatMatches")
        val message = requireNotNull(contextValue).getString(
            R.string.auto_frame_rate_applying,
            newMode?.physicalWidth,
            newMode?.physicalHeight,
            newMode?.refreshRate
        )
        Log.d(TAG, message)
        // MessageHelpers.showLongMessage(getActivity(), message);
        if (isPlayerShown() && !playerData.isVideoOff) {
            maybePausePlayback()
            if (isHoldPause()) {
                holdPlayback()
            }
        } else if (playerData.isVideoOff) {
            // FIX: Audio only: nothing to see, the sound isn't stopped for the display's switch (e.g. back to the original mode, see
            // applyAfr)
            restorePlayback("audio only")
            releasePlayback("audio only")
        } else {
            // FIX: Android doesn't switch the display for a player hidden (see onVideoLoaded): neither paused for nor counted. Held for once
            // it's shown again in another mode (see onPlayerShown).
            restorePlayback("player hidden")
            releasePlayback("player hidden")
        }
        playerData.afrSwitchTimeMs = System.currentTimeMillis()
    }

    override fun onModeError(newMode: Mode?) {
        if (contextValue == null) {
            return
        }

        // This error could appear even on success.
        val msg = requireNotNull(contextValue).getString(R.string.msg_mode_switch_error, if (newMode != null) UhdHelper.toResolution(newMode) else null)
        Log.e(TAG, msg)
        // The display reported another mode (one of the same size and rate is the one asked for, see UhdHelper#isSameMode): not made.
        // Two of a mode skip it (see DisplaySyncHelper#FAILED_SWITCHES_TO_SKIP). FIX: none, the display has one mode (see
        // DisplaySyncHelper#syncDisplayMode): nothing failed, and it was told as "Failed: mode unknown" for each video.
        if (newMode != null) {
        } else {
            val currentMode = currentModeValue
        }

        requestedModeValue = null
        // FIX: a switch the display refused isn't one it didn't report: not counted as one (see countModeSwitch)
        isUnconfirmedPending = false

        // FIX: a mode kept is the one the display is in now, not the one a switch before was made to (see keepOrClearMode)
        if (modeSyncManager.isKeepingMode()) {
            keepOrClearMode(currentModeValue)
        }

        // Seems that the device doesn't support direct mode switching.
        // Use tvQuickActions instead: paused for its switch (see TvQuickActions#sendStartAFR).
        // FIX: not for a switch the display didn't make: nothing switches, and one timed out (15 s) paused a video playing all along. A
        // pause for its start ends as it would.
        if (newMode == null) {
            maybePausePlayback()
        }

        releasePlayback("error")
    }

    override fun onModeCancel(reason: String) {
        // FIX: the system made the switch for the surface's frame rate before the AFR was applied (see checkSystemSwitch): told and let
        // go as a switch made. It was told as "No switch: ... matches".
        if (isSystemSwitchMade()) {
            onSystemSwitchMade()
            return
        }

        isUnconfirmedPending = false

        // FIX: the AFR applied again (e.g. the quality dialog closed) with the display still in the mode switched to for the video: no
        // switch needed then, but "No switch: ... matches" took the place of the switch made
        if (switchedMode == null || !UhdHelper.isSameMode(switchedMode, currentModeValue)) {
        }

        requestedModeValue = null

        // FIX: no switch made (e.g. the display already in the video's mode, or "Keep refresh rate" turned on during it): the mode kept
        // stayed the one of before, or none (see keepOrClearMode)
        if (isAppAfrActive()) {
            keepOrClearMode(currentModeValue)
        }
        restorePlayback("no mode switch")
        releasePlayback("cancelled")
    }

    override fun onModeEnd(reported: Boolean) {
        // FIX: the hold that timed out during the switch is counted now (see countModeSwitch): made, but not reported
        if (!reported && isUnconfirmedPending && requestedModeValue != null) {
            isUnconfirmedPending = false

            // Still held (e.g. for the video loaded again): counted as the hold ends below (see countModeSwitch), not twice
            if (!isHeld) {
                addUnconfirmedSwitch()
            }
        }

        val requestedMode = requestedModeValue

        if (requestedMode != null) {
            keepOrClearMode(requestedMode)
            switchedMode = requestedMode
            requestedModeValue = null

            // FIX: reported after the hold ended (see holdPlayback), the display reports all the same: it was counted as one that
            // doesn't, and once held for less (UNCONFIRMED_MODE_SWITCH_TIMEOUT_MS), its reports always came after, and it stayed so.
            // Found made once the wait timed out, it wasn't reported: still counted as not.
            if (reported && !isHeld) {
                countModeSwitch(MODE_SWITCH_REPORTED)
            }
        }

        if (reported && isHeld && playerData.afrPauseMs == PlayerData.AFR_PAUSE_AUTO) {
            // "Automatic": the TV is given a moment to show the new mode
            postReleaseAfterMargin(MODE_SWITCH_REPORTED)
            return
        }

        releasePlayback(if (reported) MODE_SWITCH_REPORTED else MODE_SWITCH_TIMED_OUT)
    }

    override fun onEngineReleased() {
        // FIX: the engine released during a pause or hold (e.g. the quality changed, or the decoder fell back after the switch): the
        // play state saved for the reload (see VideoStateController#onEngineReleased) was the paused player's, and the video stayed
        // paused once loaded again. It's the one the pause or hold saved.
        val stateController = stateControllerValue
        if (stateController != null && (isPlayBlocked || isHeld)) {
            stateController.updatePlayEnabled(savedPlay)
        }

        // FIX: asked for after the player left (within half a second of a load): the display switched for a window going away, and
        // back after. The pause is dropped at the reload (see onVideoLoaded), the play state above restored.
        Utils.removeCallbacks(applyAfrValue)
        Utils.removeCallbacks(playbackResumeHandler)
        Utils.removeCallbacks(checkSystemSwitchValue)
        systemSwitchMode = null
        isFrameRateAwaitedValue = false
        isFrameRateCheckPending = false
        isTrackCheckPending = false

        releasePlayback("engine released")
        isVideoLoaded = false // loaded again with the engine

        // FIX: the player left (Back, Home) before the display switched: the switch is never made without its window, and its timeout
        // counted it as one the display refused, two of a mode skipping it till the app restarts (see
        // DisplaySyncHelper#FAILED_SWITCHES_TO_SKIP). The next video asks for its own.
        cancelPendingSwitch()
        requestedModeValue = null
        // FIX: not for a card's preview (see BasePlayerController#isEmbedPlayer): the display isn't the player's, and each preview
        // stopped put off the original mode's save (see DisplaySyncHelper#saveOriginalState) and sent the AFR daemon a stop
        if (isEmbedPlayer()) {
            return
        }

        // The display goes back by itself once the player is gone: not to be saved as the original meanwhile (see
        // DisplaySyncHelper#saveOriginalState)
        autoFrameRateHelper.onDisplayGoingBack()

        if (playerData.isAfrEnabled) {
            applyAfrStopDelayed()
        }
    }

    private fun applyAfrStopDelayed() {
        Utils.postDelayed(applyAfrStopValue, 200)
    }

    private fun applyAfrStop() {
        // Send data to AFR daemon via tvQuickActions app
        TvQuickActions.sendStopAFR(contextValue)
    }

    private fun onFpsCorrectionClick() {
        autoFrameRateHelper.updateFpsCorrectionEnabled(playerData.isAfrFpsCorrectionEnabled)
    }

    private fun onResolutionSwitchClick() {
        autoFrameRateHelper.updateResolutionSwitchEnabled(playerData.isAfrResSwitchEnabled, playerData.isAfrEnabled)
    }

    private fun onDoubleRefreshRateClick() {
        autoFrameRateHelper.updateDoubleRefreshRateEnabled(playerData.isDoubleRefreshRateEnabled)
    }

    fun onSkip24RateClick() {
        autoFrameRateHelper.updateSkip24RateEnabled(playerData.isSkip24RateEnabled)
    }

    private fun applyAfrWrapper() {
        if (playerData.isAfrEnabled) {
            AppDialogEntryPoint.from(contextValue).showDialogMessage("Applying AFR...", applyAfrValue, 1_000)
        }
    }

    /**
     * Sometimes AFR is not working on activity startup. Trying to fix with delay.
     */
    private fun applyAfrDelayed() {
        Utils.postDelayed(applyAfrValue, AUTO_FRAME_RATE_DELAY_MS)
    }

    open fun applyAfr() {
        if (playerProp == null) {
            return
        }

        Utils.removeCallbacks(checkSystemSwitchValue) // applied now
        // FIX: the user's settings, changed meanwhile: the AFR panel of the player's button (see AutoFrameRateSettingsPresenter) applies
        // the AFR as it closes, and its frame rate correction, resolution switch, double refresh rate and Skip 24 fps waited for the player
        // to be shown again (see onViewResumed)
        syncSettings()

        // Applied once the video's frame rate is timed, if soon: the display isn't switched for 60 fps, then again for 59.94
        isFrameRateAwaitedValue = isFrameRateAwaited()

        if (isFrameRateAwaitedValue) {
            Utils.postDelayed(applyAfrValue, Math.max(0, frameRateWaitEndMs - SystemClock.uptimeMillis()))
            return
        }

        updateHintAndBackend() // the switch works its mode out again, with the display's mode as it is then

        if (isEmbedPreviewWithAfr()) {
            return
        }

        wasAfrEnabled = playerData.isAfrEnabled

        if (!skipAfr() && playerData.isAfrEnabled) {
            // The AFR turned on after the player started (see onInit): the display's mode before its first switch is the original
            if (autoFrameRateHelper.originalModeValue == null) {
                autoFrameRateHelper.saveOriginalState(activity)
            }

            val videoFormat = requireNotNull(playerProp).videoFormatValue
            applyAfr(videoFormat, false)
            // Send data to AFR daemon via tvQuickActions app
            TvQuickActions.sendStartAFR(contextValue, videoFormat)
        } else {
            // FIX: the video was stopped at load for a switch that isn't made now (e.g. the AFR turned off meanwhile): a restore that
            // switches stops it again (see onModeStart), one that doesn't left it stopped for good with a pause chosen by the user.
            // FIX: let go after the restore asked, not before: a switch back held for at load (see isModeSwitchComing) played on into it.
            if (!restoreAfr()) {
                restorePlayback("no mode switch")
                releasePlayback("cancelled")
            }
        }
    }

    /**
     * The app's AFR, applied for the video loaded, waits for its frame rate timed (see isFrameRateTiming)
     */
    private fun isFrameRateAwaited(): Boolean = isVideoLoaded && isAppAfrActive() && isFrameRateTiming()

    /**
     * The video's frame rate is being timed (see FrameRateMeter), the display's mode depends on it (e.g. 59.94 or 60 Hz for 60 fps,
     * see AutoFrameRateHelper#getPlayFrameRate), and the video loaded less than FRAME_RATE_WAIT_MS ago
     */
    private fun isFrameRateTiming(): Boolean {
        if (SystemClock.uptimeMillis() >= frameRateWaitEndMs) {
            return false
        }

        val format = requireNotNull(playerProp).videoFormatValue

        return format != null && format.measuredFrameRate == 0f && autoFrameRateHelper.isModeOfMeasuredRate(format)
    }

    /**
     * FIX: YouTube tells 59.94 and 60 fps alike, and the fps correction took 60 for 59.94: a true 60 played at 59.94 Hz, and without it
     * a 59.94 at 60 Hz, a frame repeated or skipped every 16.7 s. The display's mode is the one of the rate timed from the video's frames
     * (see FrameRateMeter): the AFR waited for it (see isFrameRateAwaited), or, applied before it was known, applied again if it's
     * another mode.
     */
    @VisibleForTesting
    fun onFrameRateMeasured() {
        if (!isVideoLoaded || playerProp == null || stateControllerValue == null) {
            return
        }

        if (isFrameRateAwaitedValue) {
            Utils.removeCallbacks(applyAfrValue)
            applyAfr()
            return
        }

        if (!isAppAfrActive()) {
            return
        }

        // A switch in progress: to the mode instead (see AutoFrameRateHelper#apply), held for as it is
        if (requestedModeValue != null) {
            val targetMode = autoFrameRateHelper.getTargetMode(requireNotNull(playerProp).videoFormatValue)

            if (targetMode != null && !UhdHelper.isSameMode(targetMode, requestedModeValue)) {
                Log.d(TAG, "Video frame rate timed: switching to its mode instead")
                applyAfr()
            }

            return
        }

        // Held or paused: for the AFR applied soon (see applyAfrDelayed), or a switch made. FIX: a switch made (e.g. in the margin of
        // "Automatic", or the pause chosen by the user): the rate timed was dropped, and the display stayed in the mode of the rate told
        // (e.g. 60 Hz for 59.94) for the whole video. Looked at again once let go.
        if (isHeld || isPlayBlocked) {
            isFrameRateCheckPending = true
            return
        }

        // Hidden: applied once shown (see onPlayerShown)
        if (!isPlayerShown() || !isVideoModeMissing()) {
            return
        }

        Log.d(TAG, "Video frame rate timed: applying the AFR again")
        applyAfrAgain()
    }

    /**
     * The video's frame rate timed while held or paused (see onFrameRateMeasured), looked at once neither is
     */
    private fun checkFrameRateAgain() {
        if (isFrameRateCheckPending && !isHeld && !isPlayBlocked) {
            isFrameRateCheckPending = false
            Utils.post(onFrameRateMeasuredValue)
        }

        // The video's track changed meanwhile (see onTrackChanged)
        if (isTrackCheckPending && !isHeld && !isPlayBlocked) {
            isTrackCheckPending = false
            Utils.post(checkTrack)
        }
    }

    /**
     * FIX: the display was asked for its modes about 15 times a video start, and its mode for the video worked out about 6 times, on
     * the main thread: here once for the hint, the overlay and the switch coming (see AutoFrameRateHelper#isSupported, #getTargetMode),
     * and once more by the switch, with the display as it is then (see DisplaySyncHelper#syncDisplayMode): a few reads of the display
     * each. Not with the AFR off: no call to the system, as before.
     *
     * @return the display's mode for the video (see AutoFrameRateHelper#getTargetMode), for the switch coming (see isModeSwitchComing):
     * null for none, and with the app's AFR off
     */
    @Nullable
    @VisibleForTesting
    open fun updateHintAndBackend(): Mode? {
        if (playerData.isAfrEnabled) {
            autoFrameRateHelper.isSupported()
            // No call to the system: the rates the video's mode isn't of (see getRefreshRateSkipped)
            autoFrameRateHelper.updateSkippedRefreshRates(playerData.afrSkipRefreshRates)
        }

        // FIX: worked out once, for the hint and the switch coming: it was worked out again for each. FIX: and for the refresh rates
        // skipped (see getRefreshRateSkipped): it was worked out twice with one chosen.
        var targetMode: Mode? = null
        var isTargetModeFound = false
        rateSkipped = frameRateSkipped

        if (rateSkipped == null && isRefreshRateSkipChecked()) {
            targetMode = autoFrameRateHelper.getTargetMode(requireNotNull(playerProp).videoFormatValue)
            isTargetModeFound = true
            rateSkipped = getRefreshRateSkipped(targetMode)
        }

        if (!isAppAfrActive()) {
            targetMode = null
        } else if (!isTargetModeFound) {
            targetMode = autoFrameRateHelper.getTargetMode(requireNotNull(playerProp).videoFormatValue)
        }

        // Not while the video's frame rate is timed: the system would switch the display for the rate told (e.g. to 59.94 Hz for 60 fps),
        // and the AFR again for the one timed (see isFrameRateAwaited)
        val hint = if (targetMode != null && isFrameRateTiming()) null else getFrameRateHint(targetMode)
        updateFrameRateHint(hint)

        return targetMode
    }

    /**
     * Tells the player what frame rate the video surface is to tell the display (see getFrameRateHint). Nothing at all while there's
     * nothing to tell and nothing was told: with the app's AFR off, the player runs as it did before Surface#setFrameRate was used.
     */
    private fun updateFrameRateHint(@Nullable hint: VideoFrameRateHint?) {
        // FIX: not a card's preview (see BasePlayerController#isEmbedPlayer): it's told none (see skipAfr), and its clear stood for the
        // player's, whose surface, kept with its activity, told the frame rate of before on
        if (playerProp == null || isEmbedPlayer()) {
            return
        }

        if (hint == null && !isFrameRateHintSentValue) {
            return
        }

        Log.d(TAG, String.format("Video frame rate hint: %s", hint))
        requireNotNull(playerProp).updateVideoFrameRateHint(hint)
        // A null hint clears what the surface was told: none to clear after
        isFrameRateHintSentValue = hint != null
    }

    /**
     * What the video surface tells the display with Surface#setFrameRate. Only while the app's AFR switches the display
     * itself, with the window's mode (which Android honors whatever the user's "Match content frame rate" is), and only on Android 12+:
     * the surface tells the refresh rate the app chose, only for a seamless switch, so the system doesn't take the display from it (e.g.
     * to the video's 24 fps instead of the 48 Hz or the frame rate correction chosen) or make a second, heavy switch when the setting is
     * "Always". On Android 11 there's no "only if seamless": a frame rate told may switch the display a second time (e.g. the Shield's
     * own "Match content frame rate"), so nothing is told.<br/>
     * With the app's AFR off nothing is told either: the display does what it did before (whatever the system or the device does on its
     * own), and the playback is the same as before Surface#setFrameRate was used.
     *
     * @param targetMode the display's mode for the video, worked out (see AutoFrameRateHelper#getTargetMode): null for none
     * @return null for nothing
     */
    @Nullable
    private fun getFrameRateHint(@Nullable targetMode: Mode?): VideoFrameRateHint? = if (isFrameRateTold()) toFrameRateHint(autoFrameRateHelper.getRefreshRate(targetMode)) else null

    /**
     * A video plays with its frames (see skipAfr). FIX: not in PIP (see onPlayerHidden): the PIP window's surface switched the display
     * seamlessly under the Home screen.
     */
    private fun isFrameRateTold(): Boolean = isAppAfrActive()

    /**
     * A frame rate hint other than none was given to the player (see updateFrameRateHint)
     */
    @VisibleForTesting
    open fun isFrameRateHintSent(): Boolean = isFrameRateHintSentValue

    @Nullable
    private fun toFrameRateHint(refreshRate: Float): VideoFrameRateHint? = if (refreshRate > 0) VideoFrameRateHint.ofRate(refreshRate, VideoFrameRateHint.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS) else null

    /**
     * The app switches the display mode for the video itself (see applyAfr). With the AFR off, no more than a preference read.
     */
    @VisibleForTesting
    open fun isAppAfrActive(): Boolean = playerProp != null && playerData.isAfrEnabled && !skipAfr() && autoFrameRateHelper.isSupportedAsRead()

    /**
     * The app's other screens stay in the mode switched to after the player, if the user chose so (see ModeSyncManager#keepMode).
     * The original mode, or the option off, is the display's own again.
     */
    private fun keepOrClearMode(mode: Mode?) {
        val playerData = playerData
        val originalMode = autoFrameRateHelper.originalModeValue

        if (mode != null && playerData.isAfrEnabled && playerData.isAfrKeepModeEnabled &&
            originalMode != null && !UhdHelper.isSameMode(mode, originalMode) &&
            ModeSyncManager.isKeptRate(
                mode.refreshRate,
                playerData.afrKeepModeMinRate,
                playerData.afrSkipRefreshRates
            )
        ) {
            modeSyncManager.keepMode(mode)
        } else {
            modeSyncManager.clearKeptMode()
        }
    }

    /**
     * The mode the display is in now
     */
    @get:Nullable
    @VisibleForTesting
    open val currentModeValue: Mode? get() = autoFrameRateHelper.currentModeValue

    /**
     * @return true if the display is switched back (see onModeStart)
     */
    private fun restoreAfr(): Boolean {
        val msg = "Restoring original frame rate..."
        Log.d(TAG, msg)
        modeSyncManager.clearKeptMode()
        requestedModeValue = null
        return autoFrameRateHelper.restoreOriginalState(activity)
    }

    private fun applyAfr(videoFormat: FormatItem?, force: Boolean) {
        if (videoFormat != null) {
            val msg = String.format(
                "Applying afr... fps: %s, resolution: %sx%s, activity: %s",
                videoFormat.frameRate,
                videoFormat.width,
                videoFormat.height,
                requireNotNull(contextValue).javaClass.simpleName
            )
            Log.d(TAG, msg)
        }

        // FIX: with no format too (e.g. the video track gone since the load): told as no switch (see AutoFrameRateHelper#apply), the hold
        // or pause let go. A hold for the switch coming waited out its timeout (5 s), counted as a switch not reported.
        autoFrameRateHelper.apply(activity, videoFormat, force)
    }

    private fun maybePausePlayback() {
        if (playerProp == null) {
            return
        }

        var delayMs = PLAY_BLOCK_TIMEOUT_MS

        if (playerData.afrPauseMs > 0) {
            if (!isPlayBlocked) { // not foreseen by savePlayback
                // FIX: held (see holdPlayback), the player was paused by the hold: the play state is the one it saved
                isPlay = if (isHeld) isHeldPlay else stateControllerValue?.isPlayEnabled() ?: false
                isPlayBlocked = true
                updatePlayBlock()
            }
            requireNotNull(playerProp).updatePlayWhenReady(false)
            // FIX: from the switch's start: Amazon's overlay shown first took its 2 s from it (see UhdHelper#getSwitchStartDelayMs)
            delayMs = playerData.afrPauseMs + switchStartDelayMs
        }

        // Posted again: a switch asked for again doesn't end the pause sooner
        Utils.postDelayed(playbackResumeHandler, delayMs)
    }

    /**
     * Holds the playback from the start when the display mode will switch for the video (see holdPlayback)
     */
    private fun maybeHoldPlayback() {
        if (isHoldPause() && isSwitchComing) {
            holdPlayback()
        }
    }

    /**
     * The playback is held for a switch till the display reports it (see holdPlayback): the AFR pause "Never", or "Automatic" with a
     * margin after the report. Not with a pause of the user's (see maybePausePlayback).
     */
    private fun isHoldPause(): Boolean {
        val pauseMs = playerData.afrPauseMs
        return pauseMs == 0 || pauseMs == PlayerData.AFR_PAUSE_AUTO
    }

    /**
     * The display mode will switch for the video loaded: the AFR is applied for it shortly (see applyAfrDelayed)
     *
     * @param targetMode the display's mode for the video, worked out at its load (see updateHintAndBackend)
     */
    @VisibleForTesting
    open fun isModeSwitchComing(@Nullable targetMode: Mode?): Boolean {
        // FIX: not with Audio only: nothing to see, the sound isn't stopped for the display's switch (see onModeStart)
        if (playerProp == null || !playerData.isAfrEnabled || isEmbedPreviewWithAfr() || playerData.isVideoOff) {
            return false
        }

        // FIX: a video the AFR skips (e.g. a Short) switches the display back to the original mode (see applyAfr)
        if (skipAfr()) {
            return autoFrameRateHelper.isRestoreNeeded()
        }

        // Null with the app's AFR off for the video too (e.g. the display's modes not known): no switch then, as before
        return autoFrameRateHelper.isModeSwitchNeeded(targetMode)
    }

    /**
     * FIX: a mode switch stalls the video for up to 2 seconds while the audio plays on, so the video falls behind. Without a
     * pause chosen by the user, the playback waits for the display to report the new mode instead.
     */
    private fun holdPlayback() {
        if (playerProp == null) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()

        if (!isHeld) {
            isHeld = true
            heldSinceMs = nowMs
            // The pause below clears it. Paused for the user's pause too: the play state that one saved.
            isHeldPlay = if (isPlayBlocked) isPlay else stateControllerValue?.isPlayEnabled() ?: false
            updatePlayBlock()
            requireNotNull(playerProp).updatePlayWhenReady(false)
        }

        Utils.removeCallbacks(releasePlaybackValue)
        Utils.removeCallbacks(releasePlaybackAfterMargin) // another switch: held till it's reported
        // The display may never report it: on one that didn't for the last switches, no longer than the stall it holds for
        var timeoutMs = if (unconfirmedSwitches >= UNCONFIRMED_SWITCHES) UNCONFIRMED_MODE_SWITCH_TIMEOUT_MS else MODE_SWITCH_TIMEOUT_MS

        // FIX: from the AFR applied, at a load that waits for the video's frame rate timed (see isFrameRateAwaited): on such a display
        // both took 2 s, and the hold could end first, the video played a moment, then was held again for the switch
        if (isFrameRateAwaited()) {
            timeoutMs += frameRateWaitEndMs - SystemClock.uptimeMillis()
        }

        // FIX: from the switch's start: Amazon's overlay shown first (see UhdHelper#getSwitchStartDelayMs) took its 2 s from the hold, all
        // of it after a display that didn't report, and the video played as the display switched
        val startDelayMs = switchStartDelayMs
        val totalTimeoutMs = timeoutMs + startDelayMs
        // Held already (e.g. from the start, and the switch is asked for now): the timeout is the hold's, not begun again at each
        // call, with the time of a switch's stall left at least. FD9EZWET 5GGmGihSd6s: held at the start, asked again 2 s in, and a
        // switch the display never reported kept a start with its first frame decoded waiting 7.0 s.
        val minLeftMs = UNCONFIRMED_MODE_SWITCH_TIMEOUT_MS + startDelayMs
        val leftMs = Math.max(minLeftMs, totalTimeoutMs - (nowMs - heldSinceMs))
        Utils.postDelayed(releasePlaybackValue, Math.min(totalTimeoutMs, leftMs))
    }

    /**
     * @param how why it ends, e.g. [MODE_SWITCH_REPORTED]
     */
    private fun releasePlayback(how: String) {
        Utils.removeCallbacks(releasePlaybackValue)
        Utils.removeCallbacks(releasePlaybackAfterMargin)

        if (!isHeld) {
            // FIX: a switch nothing was held for (e.g. Audio only) ends here too: the track changed during it was never looked at
            checkFrameRateAgain()
            return
        }

        isHeld = false
        updatePlayBlock()
        countModeSwitch(how)

        // FIX: still paused for the user's pause (see maybePausePlayback): it plays at its end
        if (playerProp != null && !isPlayBlocked) {
            requireNotNull(playerProp).updatePlayWhenReady(isHeldPlay)
        }

        checkFrameRateAgain()
    }

    /**
     * FIX: the hold and the pause block the play state each (see holdPlayback, maybePausePlayback): one ended doesn't end the other's
     */
    private fun updatePlayBlock() {
        val stateController = stateControllerValue ?: return

        // FIX: the block taken before the other's let go: from the hold to the pause (see onVideoLoaded) none was left between, and the
        // play state restored then played the video a moment
        for (block in booleanArrayOf(true, false)) {
            if (isHeld == block) {
                stateController.blockPlay(PLAY_BLOCK_HOLD, block)
            }

            if (isPlayBlocked == block) {
                stateController.blockPlay(PLAY_BLOCK_PAUSE, block)
            }
        }
    }

    /**
     * The previous video's pause or hold let go, with neither its play state restored nor the hold counted (see countModeSwitch)
     *
     * @return true if there was one
     */
    private fun dropPlaybackBlocks(): Boolean {
        val isDropped = endPlaybackBlocks()

        val stateController = stateControllerValue
        if (isDropped && stateController != null) {
            stateController.dropPlayBlock(PLAY_BLOCK_HOLD)
            stateController.dropPlayBlock(PLAY_BLOCK_PAUSE)
        }

        return isDropped
    }

    /**
     * As dropPlaybackBlocks, with the player's blocks of the play state kept (see VideoStateController#blockPlay): for them taken again
     * at once (see onVideoLoaded)
     *
     * @return true if there was one
     */
    private fun endPlaybackBlocks(): Boolean {
        Utils.removeCallbacks(playbackResumeHandler)
        Utils.removeCallbacks(releasePlaybackValue)
        Utils.removeCallbacks(releasePlaybackAfterMargin)

        if (!isHeld && !isPlayBlocked) {
            return false
        }

        if (isHeld) {
        }

        if (isPlayBlocked) {
        }

        isHeld = false
        isPlayBlocked = false

        return true
    }

    /**
     * The switches running the display didn't report (see holdPlayback): kept over the app's runs, as the display is the same
     */
    @VisibleForTesting
    val unconfirmedSwitches: Int get() {
        if (contextValue == null) {
            return 0
        }

        val prefs = prefsValue
        // FIX: of the display whose modes they're of: another TV (or AVR) reports its switches or not on its own, and two that one didn't
        // report cut the holds of the next short for good
        val modes = modesSignatureValue

        if (modes != null && modes != prefs.getString(KEY_MODES, null)) {
            prefs.edit().putString(KEY_MODES, modes).putInt(KEY_UNCONFIRMED, 0).apply()
            return 0
        }

        return prefs.getInt(KEY_UNCONFIRMED, 0)
    }

    private fun countModeSwitch(how: String) {
        if (contextValue == null) {
            return
        }

        if (MODE_SWITCH_REPORTED == how) {
            isUnconfirmedPending = false
            prefsValue.edit().putInt(KEY_UNCONFIRMED, 0).apply()
        } else if (MODE_SWITCH_TIMED_OUT == how && isPlayerShown()) {
            // FIX: not with the player hidden meanwhile (e.g. Home pressed during the hold): Android doesn't switch the display for it
            // (see onVideoLoaded), so it wasn't the display's to report, and two cut the holds after short. FIX: the switch still going
            // on (the hold's 5 s run out before its 15 s): counted once it ends unreported (see onModeEnd). A switch the display
            // refused (see onModeError) was counted as one it didn't report, and two of a broken mode cut the holds of the modes that
            // switch short.
            if (requestedModeValue != null) {
                isUnconfirmedPending = true
            } else {
                addUnconfirmedSwitch()
            }
        }
    }

    /**
     * See AutoFrameRateHelper#getModesSignature
     */
    @get:Nullable
    @VisibleForTesting
    open val modesSignatureValue: String? get() = autoFrameRateHelper.modesSignatureValue

    private fun addUnconfirmedSwitch() {
        if (contextValue != null) {
            prefsValue.edit().putInt(KEY_UNCONFIRMED, unconfirmedSwitches + 1).apply()
        }
    }

    /**
     * See UhdHelper#getSwitchStartDelayMs
     */
    @VisibleForTesting
    open val switchStartDelayMs: Long get() = autoFrameRateHelper.switchStartDelayMs

    private val prefsValue: SharedPreferences get() = requireNotNull(contextValue).applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * With a pause chosen by the user, blocks the playback from the start when the display mode will switch for the video: not for each
     * video (a switch not needed held each start till the AFR was applied)
     */
    private fun savePlayback() {
        isPlay = stateControllerValue?.isPlayEnabled() ?: false

        if (playerData.afrPauseMs > 0 && isSwitchComing) {
            isPlayBlocked = true
            updatePlayBlock()
            // The start waits for it: a row of its own. Starts ready with their first frame up and a full buffer played seconds later,
            // and no row said why (6PYNS53T, 1P5GQ87Z, G58H8T4Y).
            // FIX: the play state was restored before (see VideoStateController#restorePosition): the video played till the AFR was
            // applied, up to half a second on, and that part, its sound with it, was lost to the switch, whatever the pause chosen
            requireNotNull(playerProp).updatePlayWhenReady(false)
            // FIX: let go by the switch's start, or its cancel or error, once the AFR is applied: with none (e.g. the video's format
            // not known yet), the video stayed paused for good. A switch's start posts it again, for its own pause.
            Utils.postDelayed(playbackResumeHandler, PLAY_BLOCK_TIMEOUT_MS)
        }
    }

    /**
     * FIX: undoes the block of savePlayback or maybePausePlayback, and nothing else: a call when the AFR was applied again (e.g. on the
     * quality dialog closed) played a video the user had paused since it started.
     *
     * @param how why the pause ends
     */
    private fun restorePlayback(how: String) {
        if (!isPlayBlocked) {
            return
        }

        isPlayBlocked = false
        // Before the play: a start that plays at once ends with it. Before the block's let go too: the last one restores the play state
        // (see VideoStateController#blockPlay).
        updatePlayBlock()

        // FIX: still held for the switch (see holdPlayback): it plays once it's reported
        if (playerProp != null && !isHeld) {
            requireNotNull(playerProp).updatePlayWhenReady(isPlay)
        }

        checkFrameRateAgain()
    }

    // Avoid nested dialogs. They have problems with timings. So player controls may hide without user interaction.
    private fun addUiOptions() {
        val hqDialogController = hQDialogController ?: return // not initialized (see onInit)

        // FIX: as read, not read again at each resume: the modes are read again for each video with the AFR on (see
        // updateHintAndBackend). The menus are made again at each resume though, and two read the display's modes for their items (see
        // createAutoFrameRateSkipRefreshRatesCategory, createAutoFrameRateModesCategory), with the AFR off too: a read each.
        val context = contextValue
        if (autoFrameRateHelper.isSupportedAsRead() && context != null) {
            val afrCategory = createAutoFrameRateCategory(
                context,
                PlayerDataEntryPoint.from(context),
                {},
                { onResolutionSwitchClick() },
                { onFpsCorrectionClick() },
                { onDoubleRefreshRateClick() },
                { onSkip24RateClick() }
            )

            val afrPauseCategory = createAutoFrameRatePauseCategory(context, PlayerDataEntryPoint.from(context))
            val keepModeCategory = createAutoFrameRateKeepModeCategory(context, PlayerDataEntryPoint.from(context))
            val skipFrameRatesCategory = createAutoFrameRateSkipFrameRatesCategory(context, PlayerDataEntryPoint.from(context))
            val skipRefreshRatesCategory = createAutoFrameRateSkipRefreshRatesCategory(context, PlayerDataEntryPoint.from(context))
            val modesCategory = createAutoFrameRateModesCategory(context)

            // Create nested dialogs

            val options = ArrayList<OptionItem>()
            options.add(
                UiOptionItem.from(afrCategory.title) {
                    val dialogPresenter = AppDialogEntryPoint.from(context)
                    dialogPresenter.appendCategory(afrCategory)
                    dialogPresenter.showDialog(afrCategory.title)
                }
            )
            options.add(
                UiOptionItem.from(afrPauseCategory.title) {
                    val dialogPresenter = AppDialogEntryPoint.from(context)
                    dialogPresenter.appendCategory(afrPauseCategory)
                    dialogPresenter.showDialog(afrPauseCategory.title)
                }
            )
            for (category in arrayOf(keepModeCategory, skipFrameRatesCategory, skipRefreshRatesCategory)) {
                options.add(
                    UiOptionItem.from(category.title) {
                        val dialogPresenter = AppDialogEntryPoint.from(context)
                        dialogPresenter.appendCategory(category)
                        dialogPresenter.showDialog(category.title)
                    }
                )
            }
            options.add(
                UiOptionItem.from(modesCategory.title) {
                    val dialogPresenter = AppDialogEntryPoint.from(context)
                    dialogPresenter.appendCategory(modesCategory)
                    dialogPresenter.showDialog(modesCategory.title)
                }
            )

            hqDialogController.addCategory(
                OptionCategory.from(
                    AUTO_FRAME_RATE_ID,
                    OptionCategory.TYPE_STRING_LIST,
                    context.getString(R.string.auto_frame_rate),
                    options
                )
            )
            hqDialogController.addOnDialogHide(applyAfrValue) // Apply NEW Settings on dialog close
        } else {
            hqDialogController.removeCategory(AUTO_FRAME_RATE_ID)
            hqDialogController.removeOnDialogHide(applyAfrValue)
        }
    }

    private fun skipAfr(): Boolean {
        val player = playerProp ?: return true

        if (player.videoProp == null) {
            return true
        }

        // NOTE: Avoid detecting shorts by Video.isShorts. Because this is working only in certain places (e.g. Shorts section).
        // Audio only: no frames to match the display to, and no mode switch to hold the playback for (see maybeHoldPlayback)
        return isEmbedPlayer() || player.durationMsValue <= SHORTS_DURATION_MIN_MS || isSkipShortsPrefs() ||
            playerData.isVideoOff || rateSkipped != null
    }

    /**
     * The user chose to skip the AFR for the video's frame rate: the display isn't switched for it, the original mode restored as for
     * a Short. No call to the system.
     *
     * @return the rate it's skipped for, e.g. "48 fps", null if not skipped
     */
    @get:Nullable
    private val frameRateSkipped: String? get() {
        val playerData = playerData

        if (playerProp == null || !playerData.isAfrEnabled || isEmbedPlayer()) {
            return null
        }

        val format = requireNotNull(playerProp).videoFormatValue

        if (format == null) {
            return null
        }

        // 59 fps as 59.94, skipped with 60 fps chosen (see AutoFrameRateHelper#toExactFrameRate)
        val frameRate = AutoFrameRateHelper.toExactFrameRate(format.frameRate)

        return if (isListedFrameRate(frameRate, playerData.afrSkipFrameRates)) UhdHelper.formatRate(frameRate) + " fps" else null
    }

    /**
     * The user chose refresh rates to skip (see getRefreshRateSkipped), and the display's modes can be read
     */
    private fun isRefreshRateSkipChecked(): Boolean {
        val playerData = playerData

        return playerProp != null && playerData.isAfrEnabled && !isEmbedPlayer() &&
            requireNotNull(playerProp).videoFormatValue != null && playerData.afrSkipRefreshRates.isNotEmpty() &&
            autoFrameRateHelper.isSupportedAsRead()
    }

    /**
     * The refresh rates the user chose to skip (e.g. a box that goes black at 48 Hz) aren't switched to: the next rate the display has
     * for the video is (see DisplaySyncHelper#setSkippedRefreshRates). The AFR is skipped, the original mode restored as for a Short,
     * only with none left: the video's mode, or the display's if none, is of a rate skipped.<br/>
     * FIX: it was skipped for the rate alone: with 47.952 Hz skipped, 23.976 fps played at the original 60 Hz, though the display had
     * 23.976 Hz.
     *
     * @param targetMode the video's mode, without the rates skipped (see AutoFrameRateHelper#getTargetMode)
     * @return the rate it's skipped for, e.g. "47.952 Hz", null if not skipped
     */
    @Nullable
    private fun getRefreshRateSkipped(@Nullable targetMode: Mode?): String? {
        if (targetMode != null) {
            return null
        }

        val unskippedMode = autoFrameRateHelper.getUnskippedTargetMode(requireNotNull(playerProp).videoFormatValue)
        val refreshRate = autoFrameRateHelper.getRefreshRate(unskippedMode)

        return if (isListedRefreshRate(refreshRate, playerData.afrSkipRefreshRates)) {
            UhdHelper.formatRate(refreshRate) + " Hz"
        } else {
            null
        }
    }

    /**
     * FIX: a card's preview (see BasePlayerController#isEmbedPlayer) plays in the browse screen's window: switching it back to the
     * original mode let go of the mode kept after the player (see keepOrClearMode), and held the preview for the switch. With the app's
     * AFR on, the preview leaves the display as it is. With it off, as before.
     */
    private fun isEmbedPreviewWithAfr(): Boolean = isEmbedPlayer() && playerData.isAfrEnabled

    private fun isSkipShortsPrefs(): Boolean {
        val player = playerProp ?: return false
        val video = player.videoProp

        return playerData.isSkipShortsEnabled &&
            (video?.isShorts == true || player.durationMsValue <= SHORTS_DURATION_MAX_MS)
    }

    companion object {
        private const val MODE_SWITCH_REPORTED = "reported"
        private const val MODE_SWITCH_TIMED_OUT = "timed out"
        private const val MODE_SWITCH_BY_SYSTEM = "by system"

        /**
         * The video's frame rate is one listed (in thousandths of fps), or its NTSC twin (e.g. 47.952 fps for 48): YouTube tells 24 fps
         * for 23.976
         */
        @VisibleForTesting
        fun isListedFrameRate(frameRate: Float, ratesMilli: List<Int>): Boolean {
            for (rateMilli in ratesMilli) {
                val rate = rateMilli / 1000f

                if (UhdHelper.isSameRate(frameRate, rate) || UhdHelper.isSameRate(frameRate, rate * 1000f / 1001f)) {
                    return true
                }
            }

            return false
        }

        /**
         * The refresh rate is one listed (in thousandths of Hz), as the display's modes have them: 47.952 Hz and 48 Hz apart
         */
        @VisibleForTesting
        fun isListedRefreshRate(refreshRate: Float, ratesMilli: List<Int>): Boolean = UhdHelper.isListedRate(refreshRate, ratesMilli)

        fun createAutoFrameRateCategory(context: Context, playerData: PlayerData): OptionCategory = createAutoFrameRateCategory(context, playerData, {}, {}, {}, {}, {})

        fun createAutoFrameRateCategory(
            context: Context,
            playerData: PlayerData,
            onAfrCallback: Runnable,
            onResolutionCallback: Runnable,
            onFpsCorrectionCallback: Runnable,
            onDoubleRefreshRateCallback: Runnable,
            onSkip24RateCallback: Runnable
        ): OptionCategory {
            val afrEnable = context.getString(R.string.auto_frame_rate)
            val afrEnableDesc = context.getString(R.string.auto_frame_rate_desc)
            val fpsCorrection = context.getString(R.string.frame_rate_correction, "24->23.97, 30->29.97, 60->59.94")
            val resolutionSwitch = context.getString(R.string.resolution_switch)
            val doubleRefreshRate = context.getString(R.string.double_refresh_rate)
            val skip24Rate = context.getString(R.string.skip_24_rate)
            val skipShorts = context.getString(R.string.skip_shorts)
            val options = ArrayList<OptionItem>()

            val afrEnableOption = UiOptionItem.from(afrEnable, afrEnableDesc, { optionItem ->
                playerData.isAfrEnabled = optionItem.isSelected()
                if (!optionItem.isSelected()) {
                    ModeSyncManager.instance.clearKeptMode()
                }
                onAfrCallback.run()
            }, playerData.isAfrEnabled)
            val afrResSwitchOption = UiOptionItem.from(resolutionSwitch, { optionItem ->
                playerData.isAfrResSwitchEnabled = optionItem.isSelected()
                onResolutionCallback.run()
            }, playerData.isAfrResSwitchEnabled)
            val afrFpsCorrectionOption = UiOptionItem.from(fpsCorrection, { optionItem ->
                playerData.isAfrFpsCorrectionEnabled = optionItem.isSelected()
                onFpsCorrectionCallback.run()
            }, playerData.isAfrFpsCorrectionEnabled)
            val doubleRefreshRateOption = UiOptionItem.from(doubleRefreshRate, { optionItem ->
                playerData.isDoubleRefreshRateEnabled = optionItem.isSelected()
                onDoubleRefreshRateCallback.run()
            }, playerData.isDoubleRefreshRateEnabled)
            val skip24RateOption = UiOptionItem.from(skip24Rate, { optionItem ->
                playerData.isSkip24RateEnabled = optionItem.isSelected()
                onSkip24RateCallback.run()
            }, playerData.isSkip24RateEnabled)
            val skipShortsOption = UiOptionItem.from(skipShorts, { optionItem ->
                playerData.isSkipShortsEnabled = optionItem.isSelected()
            }, playerData.isSkipShortsEnabled)

            afrResSwitchOption.setRequired(afrEnableOption)
            afrFpsCorrectionOption.setRequired(afrEnableOption)
            doubleRefreshRateOption.setRequired(afrEnableOption)
            skip24RateOption.setRequired(afrEnableOption)
            skipShortsOption.setRequired(afrEnableOption)

            options.add(afrEnableOption)
            options.add(afrResSwitchOption)
            options.add(afrFpsCorrectionOption)
            options.add(doubleRefreshRateOption)
            options.add(skip24RateOption)
            options.add(skipShortsOption)

            return OptionCategory.toggleList(AUTO_FRAME_RATE_ID, afrEnable, options)
        }

        fun createAutoFrameRatePauseCategory(context: Context, playerData: PlayerData): OptionCategory {
            val title = context.getString(R.string.auto_frame_rate_pause)

            val options = ArrayList<OptionItem>()

            for (pauseMs in Helpers.range(0, 15_000, 250)) {
                @SuppressLint("StringFormatMatches")
                val optionTitle =
                    if (pauseMs == 0) context.getString(R.string.option_never) else context.getString(R.string.auto_frame_rate_sec, pauseMs / 1_000f)
                options.add(
                    UiOptionItem.from(optionTitle, { _ ->
                        playerData.afrPauseMs = pauseMs
                        playerData.isAfrEnabled = true
                    }, pauseMs == playerData.afrPauseMs)
                )

                if (pauseMs == 0) {
                    // Under "Never": waits for the display to report the switch, then a moment for the TV (see AUTO_PAUSE_MARGIN_MS)
                    options.add(
                        UiOptionItem.from(context.getString(R.string.auto_frame_rate_pause_auto), { _ ->
                            playerData.afrPauseMs = PlayerData.AFR_PAUSE_AUTO
                            playerData.isAfrEnabled = true
                        }, playerData.afrPauseMs == PlayerData.AFR_PAUSE_AUTO)
                    )
                }
            }

            return OptionCategory.from(AUTO_FRAME_RATE_VIDEO_PAUSE_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        /**
         * "Keep the refresh rate after leaving the player": off, or the lowest refresh rate kept (see PlayerData#getAfrKeepModeMinRate),
         * e.g. 50 Hz and above keeps the 50 Hz of a 25 fps video, and lets the display go back to its own after a 24 Hz one
         */
        fun createAutoFrameRateKeepModeCategory(context: Context, playerData: PlayerData): OptionCategory {
            val title = context.getString(R.string.auto_frame_rate_keep_mode)
            val options = ArrayList<OptionItem>()
            // FIX: with the AFR off nothing is kept: "Disabled" is the one chosen, not the keep mode left on (chosen, it turns the AFR on)
            val isKeeping = playerData.isAfrKeepModeEnabled && playerData.isAfrEnabled

            options.add(
                UiOptionItem.from(context.getString(R.string.option_disabled), { _ ->
                    playerData.applyAfrKeepModeEnabled(false)
                    ModeSyncManager.instance.clearKeptMode()
                }, !isKeeping)
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.auto_frame_rate_keep_mode_any),
                    context.getString(R.string.auto_frame_rate_keep_mode_desc),
                    { setKeepMode(playerData, 0) },
                    isKeeping && playerData.afrKeepModeMinRate <= 0
                )
            )

            for (minRate in KEEP_MODE_MIN_RATES) {
                options.add(
                    UiOptionItem.from(
                        context.getString(R.string.auto_frame_rate_keep_mode_min, minRate),
                        { setKeepMode(playerData, minRate) },
                        isKeeping && playerData.afrKeepModeMinRate == minRate
                    )
                )
            }

            return OptionCategory.from(AUTO_FRAME_RATE_KEEP_MODE_ID, OptionCategory.TYPE_RADIO_LIST, title, options)
        }

        /**
         * The keep mode on with the lowest rate kept, the AFR on as with a pause chosen. A mode kept below it is let go now.
         */
        private fun setKeepMode(playerData: PlayerData, minRate: Int) {
            playerData.applyAfrKeepModeMinRate(minRate)
            playerData.applyAfrKeepModeEnabled(true)
            playerData.isAfrEnabled = true

            ModeSyncManager.instance.clearKeptModeIfNotKept(minRate, playerData.afrSkipRefreshRates)
        }

        /**
         * The video frame rates the AFR is skipped for (see PlayerData#getAfrSkipFrameRates): several may be chosen
         */
        fun createAutoFrameRateSkipFrameRatesCategory(context: Context, playerData: PlayerData): OptionCategory {
            val title = context.getString(R.string.auto_frame_rate_skip_frame_rates)
            val options = ArrayList<OptionItem>()

            for (rateMilli in SKIP_FRAME_RATES) {
                val rate = rateMilli / 1000f
                // e.g. "24 / 23.976 fps": its NTSC twin is skipped too (see isListedFrameRate)
                val rateTitle = if (rateMilli % 6_000 == 0 && rateMilli >= 24_000) {
                    UhdHelper.formatRate(rate) + " / " + UhdHelper.formatRate(rate * 1000f / 1001f) + " fps"
                } else {
                    UhdHelper.formatRate(rate) + " fps"
                }
                options.add(
                    UiOptionItem.from(
                        rateTitle,
                        { optionItem -> playerData.setAfrSkipFrameRate(rateMilli, optionItem.isSelected()) },
                        playerData.afrSkipFrameRates.contains(rateMilli)
                    )
                )
            }

            return OptionCategory.toggleList(AUTO_FRAME_RATE_SKIP_FRAME_RATES_ID, title, options)
        }

        /**
         * The display refresh rates the AFR doesn't switch to (see PlayerData#getAfrSkipRefreshRates): those of the display's modes, several
         * may be chosen. FIX: a mode kept after the player at a rate chosen is let go now: the app's screens stayed in it till a video
         * played.
         */
        fun createAutoFrameRateSkipRefreshRatesCategory(context: Context, playerData: PlayerData): OptionCategory {
            val title = context.getString(R.string.auto_frame_rate_skip_refresh_rates)
            val rates = getModeRates(UhdHelper(context).supportedModes)

            if (rates.isEmpty()) {
                return OptionCategory.from(
                    AUTO_FRAME_RATE_SKIP_REFRESH_RATES_ID,
                    OptionCategory.TYPE_LONG_TEXT,
                    title,
                    UiOptionItem.from(context.getString(R.string.auto_frame_rate_skip_refresh_rates_none))
                )
            }

            val options = ArrayList<OptionItem>()

            for (rateMilli in rates) {
                options.add(
                    UiOptionItem.from(
                        UhdHelper.formatRate(rateMilli / 1000f) + " Hz",
                        { optionItem ->
                            playerData.setAfrSkipRefreshRate(rateMilli, optionItem.isSelected())
                            ModeSyncManager.instance.clearKeptModeIfNotKept(
                                playerData.afrKeepModeMinRate,
                                playerData.afrSkipRefreshRates
                            )
                        },
                        playerData.afrSkipRefreshRates.contains(rateMilli)
                    )
                )
            }

            return OptionCategory.toggleList(AUTO_FRAME_RATE_SKIP_REFRESH_RATES_ID, title, options)
        }

        /**
         * The refresh rates of the modes, each once, lowest first, in thousandths of Hz (e.g. 47952)
         */
        @VisibleForTesting
        fun getModeRates(@Nullable modes: Array<Mode>?): List<Int> {
            val result = ArrayList<Int>()

            if (modes == null) {
                return result
            }

            for (mode in modes) {
                val rateMilli = Math.round(mode.refreshRate * 1000)

                if (rateMilli > 0 && !result.contains(rateMilli)) {
                    result.add(rateMilli)
                }
            }

            result.sort()

            return result
        }

        fun createAutoFrameRateModesCategory(context: Context): OptionCategory {
            val title = context.getString(R.string.auto_frame_rate_modes)

            val uhdHelper = UhdHelper(context)

            val supportedModes = uhdHelper.supportedModes
            supportedModes.sort()

            val result = StringBuilder()

            for (mode in supportedModes) {
                result.append(String.format("%sx%s@%s\n", mode.physicalWidth, mode.physicalHeight, mode.refreshRate))
            }

            return OptionCategory.from(
                AUTO_FRAME_RATE_MODES_ID,
                OptionCategory.TYPE_LONG_TEXT,
                title,
                UiOptionItem.from(result.toString())
            )
        }

        private val TAG = AutoFrameRateController::class.java.simpleName
        private const val AUTO_FRAME_RATE_DELAY_MS = 500L

        /**
         * The AFR waits for the video's frame rate timed (see isFrameRateAwaited) this long from its load at most
         */
        private const val FRAME_RATE_WAIT_MS = 2_000L
        private const val AUTO_FRAME_RATE_ID = 21
        private const val AUTO_FRAME_RATE_VIDEO_PAUSE_ID = 22
        private const val AUTO_FRAME_RATE_MODES_ID = 23
        private const val AUTO_FRAME_RATE_KEEP_MODE_ID = 24
        private const val AUTO_FRAME_RATE_SKIP_FRAME_RATES_ID = 25
        private const val AUTO_FRAME_RATE_SKIP_REFRESH_RATES_ID = 26

        /**
         * The lowest refresh rates the keep mode may keep (see PlayerData#getAfrKeepModeMinRate), in Hz
         */
        private val KEEP_MODE_MIN_RATES = intArrayOf(30, 40, 48, 50, 60)

        /**
         * The video frame rates the AFR may be skipped for (see PlayerData#getAfrSkipFrameRates), in thousandths of fps: each its NTSC
         * twin too (see isListedFrameRate)
         */
        private val SKIP_FRAME_RATES = intArrayOf(15_000, 24_000, 25_000, 30_000, 48_000, 50_000, 60_000)
        private const val SHORTS_DURATION_MIN_MS = 30 * 1_000L
        private const val SHORTS_DURATION_MAX_MS = 61 * 1_000L

        /** The longest wait for the display to report a mode switch */
        private const val MODE_SWITCH_TIMEOUT_MS = 5_000L

        /**
         * A pause for a switch (see maybePausePlayback) with no pause of the user's to wait for, and the longest one blocked for a switch
         * that never starts (see savePlayback)
         */
        private const val PLAY_BLOCK_TIMEOUT_MS = 5_000L

        /**
         * The wait on a display that didn't report UNCONFIRMED_SWITCHES switches running: as long as the stall the hold is for (see
         * holdPlayback), not the whole timeout each time (DBRPJG76: 12 starts held 5.5 s, none reported)
         */
        private const val UNCONFIRMED_MODE_SWITCH_TIMEOUT_MS = 2_000L

        @VisibleForTesting
        val UNCONFIRMED_SWITCHES = 2

        /**
         * With the AFR pause "Automatic" (see PlayerData#AFR_PAUSE_AUTO): the wait after the display reports the switch, for the TV to
         * show the picture. Android reports the box's switch only: the TV takes a moment more to lock on to the new signal.
         */
        @VisibleForTesting
        val AUTO_PAUSE_MARGIN_MS = 1_000L
        private const val PREFS = "afr_mode_switches"
        private const val KEY_UNCONFIRMED = "unconfirmed"

        /**
         * The display's modes the switches not reported were counted for (see getUnconfirmedSwitches)
         */
        private const val KEY_MODES = "modes"

        /**
         * How often the display is looked at for a switch the system makes before the AFR is applied (see checkSystemSwitch)
         */
        private const val SYSTEM_SWITCH_CHECK_MS = 100L

        /**
         * The AFR's blocks of the play state restored at a load (see VideoStateController#blockPlay)
         */
        private const val PLAY_BLOCK_HOLD = "AFR hold"
        private const val PLAY_BLOCK_PAUSE = "AFR pause"

        /**
         * Of a switch, for the debug overlay: Android's word, which the display may not keep (see onModeStart)
         */
        // Android's word, from the modes the box lists (Display.Mode#getAlternativeRefreshRates), not the user's "Match content frame rate":
        // the box or the TV may still blank the screen
        private const val SEAMLESS = " (seamless per Android)"
        private const val NOT_SEAMLESS = " (not seamless)"
    }
}
