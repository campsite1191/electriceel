package com.campsite1191.cove.smartyoutubetv2.common.autoframerate

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.Window
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplaySyncHelper
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplaySyncHelper.AutoFrameRateListener
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.UhdHelper
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import kotlin.math.abs

class AutoFrameRateHelper private constructor(context: Context?) {
    private val syncHelper = DisplaySyncHelper(context)

    private var isFpsCorrectionEnabled = false
    private var listener: AutoFrameRateListener? = null

    /**
     * Whether apply would switch the display mode for the video
     */
    fun isModeSwitchNeeded(format: FormatItem?): Boolean = isModeSwitchNeeded(getTargetMode(format))

    /**
     * Whether apply would switch the display to the mode (see getTargetMode)
     */
    fun isModeSwitchNeeded(targetMode: Mode?): Boolean =
        targetMode != null && !targetMode.equals(syncHelper.getCurrentMode())

    /**
     * The mode apply would ask for the video, null if none or not known
     */
    fun getTargetMode(format: FormatItem?): Mode? {
        if (format == null || !isSupportedAsRead()) {
            return null
        }

        return syncHelper.getTargetMode(format.width, correctFrameRate(format))
    }

    /**
     * The mode apply asks for the video depends on its frame rate timed (see getPlayFrameRate): e.g. 59.94 or 60 Hz for 60 fps, not
     * with a display that has one of them only
     */
    fun isModeOfMeasuredRate(format: FormatItem?): Boolean {
        if (format == null || !isSupportedAsRead()) {
            return false
        }

        val exactRate = toExactFrameRate(format.frameRate)
        val ntscRate = getCorrectedFrameRate(format.frameRate, true)

        // Of one rate (e.g. 25, or 59 for 59.94)
        if (exactRate == ntscRate) {
            return false
        }

        val exactMode = syncHelper.getTargetMode(format.width, exactRate)
        val ntscMode = syncHelper.getTargetMode(format.width, ntscRate)

        return if (exactMode != null) !exactMode.equals(ntscMode) else ntscMode != null
    }

    /**
     * The mode apply would ask for the video if the user skipped no refresh rate (see setSkippedRefreshRates), null if none or not
     * known
     */
    fun getUnskippedTargetMode(format: FormatItem?): Mode? {
        if (format == null || !isSupportedAsRead()) {
            return null
        }

        return syncHelper.getTargetMode(format.width, correctFrameRate(format), false)
    }

    /**
     * The refresh rates the user skips (see DisplaySyncHelper#setSkippedRefreshRates), in thousandths of Hz. No call to the system.
     */
    fun setSkippedRefreshRates(ratesMilli: List<Int>?) {
        syncHelper.setSkippedRefreshRates(ratesMilli)
    }

    /**
     * The refresh rate of the mode apply would ask for (see getTargetMode), or the one the display is in if none. 0 if not known.
     */
    fun getRefreshRate(targetMode: Mode?): Float {
        val mode = targetMode ?: syncHelper.getCurrentMode()

        return mode?.getRefreshRate() ?: 0f
    }

    /**
     * The mode the display is in, null if not known
     */
    fun getCurrentMode(): Mode? = syncHelper.getCurrentMode()

    /**
     * Reads the display's modes again (e.g. after the HDMI link was made again)
     */
    fun isSupported(): Boolean {
        resetStats()
        return syncHelper.supportsDisplayModeChangeComplex()
    }

    /**
     * As isSupported last read it, with no call to the system after the first: for the checks made many times a video start, and for
     * apply and the restore, which follow a read (see AutoFrameRateController#updateHintAndBackend)
     */
    fun isSupportedAsRead(): Boolean = syncHelper.supportsDisplayModeChangeComplex()

    fun isResolutionSwitchEnabled(): Boolean = syncHelper.isResolutionSwitchEnabled()

    fun setResolutionSwitchEnabled(enabled: Boolean, force: Boolean) {
        if (force) {
            val originalMode = syncHelper.getOriginalMode()
            val newMode = syncHelper.getNewMode()

            if (originalMode != null && newMode != null) {
                if (enabled) {
                    syncHelper.setResolutionSwitchEnabled(true)
                    //syncMode(mCurrentFormat.first, mCurrentFormat.second);
                } else {
                    //syncMode(originalMode.getPhysicalWidth(), newMode.getRefreshRate());
                    syncHelper.setResolutionSwitchEnabled(false)
                }
            }
        } else {
            syncHelper.setResolutionSwitchEnabled(enabled)
        }
    }

    /**
     * How long the switch asked for waits before it starts, in ms (see UhdHelper#getSwitchStartDelayMs)
     */
    fun getSwitchStartDelayMs(): Long = syncHelper.getSwitchStartDelayMs()

    /**
     * The display's mode shows the format's frames evenly (see DisplaySyncHelper#MATCH_TOLERANCE), e.g. 30 fps on 60 Hz: false if not
     * known
     */
    fun isPlayedEvenly(format: FormatItem?): Boolean {
        val currentMode = syncHelper.getCurrentMode()

        if (format == null || currentMode == null) {
            return false
        }

        return DisplaySyncHelper.getCadenceError(currentMode.getRefreshRate(), correctFrameRate(format)) <
            DisplaySyncHelper.MATCH_TOLERANCE
    }

    /**
     * The display's modes, as last read (see isSupported): one string each set of them, null if not read
     */
    fun getModesSignature(): String? = syncHelper.getModesSignature()

    /**
     * Stops waiting for the switch in progress, without a callback (see DisplaySyncHelper#cancelPendingSwitch)
     */
    fun cancelPendingSwitch() {
        syncHelper.cancelPendingSwitch()
    }

    /**
     * The display's mode before the app's switches (see saveOriginalState), null if not known
     */
    fun getOriginalMode(): Mode? = syncHelper.getOriginalMode()

    fun saveOriginalState(activity: Activity?) {
        setContext(activity)

        if (activity == null) {
            Log.e(TAG, "Activity in null. exiting...")
            return
        }

        if (!isSupported()) {
            return
        }

        syncHelper.saveOriginalState()
    }

    fun apply(activity: Activity?, format: FormatItem?) {
        apply(activity, format, false)
    }

    fun apply(activity: Activity?, format: FormatItem?, force: Boolean) {
        setContext(activity)

        if (activity == null) {
            Log.e(TAG, "Activity in null. exiting...")
            listener?.onModeCancel("no window")
            return
        }

        if (format == null) {
            Log.e(TAG, "Can't apply mode change: format is null")
            listener?.onModeCancel("format unknown")
            return
        }

        if (!isSupportedAsRead()) {
            Log.e(TAG, "Autoframerate not supported. Exiting...")
            listener?.onModeCancel("modes not supported")
            return
        }

        // FIX: calls were dropped for 5 s after one: a video started within 5 s of the last one's switch (e.g. the next in a playlist)
        // was played in the mode of the last. A call for the mode being switched to already isn't another switch (see
        // DisplaySyncHelper#syncDisplayMode), and one for another mode switches to it instead (see UhdHelper#setPreferredDisplayModeId).
        val width = format.width
        val frameRate = correctFrameRate(format)

        Log.d(TAG, String.format("Applying mode change... Video fps: %s, width: %s, height: %s", frameRate, width, format.height))

        // The activity and the support checked above: not again
        syncHelper.syncDisplayMode(activity.getWindow(), width, frameRate, force)
    }

    /**
     * @return true if the display is switched back
     */
    fun restoreOriginalState(activity: Activity?): Boolean = restoreOriginalState(activity, false)

    private fun restoreOriginalState(activity: Activity?, force: Boolean): Boolean {
        if (activity == null) {
            Log.e(TAG, "activity == null")
            return false
        }

        if (!isSupportedAsRead()) {
            Log.d(TAG, "restoreOriginalState: autoframerate not enabled... exiting...")
            return false
        }

        Log.d(TAG, "Restoring original mode...")

        val result = syncHelper.restoreOriginalState(activity.getWindow(), force)

        Log.d(TAG, "Restore mode result: $result")

        return result
    }

    /**
     * Whether restoreOriginalState would switch the display back
     */
    fun isRestoreNeeded(): Boolean = isSupportedAsRead() && syncHelper.isRestoreNeeded()

    /**
     * FIX: the mode asked for a video stays on the player's window after it. A video opened in that player while it was away (a
     * link, a launcher card) brought the window back with it, and the display switched to the old video's mode before apply
     * switched it to the new one's. Released, the display stays as it is until apply.<br></br>
     * FIX: with a mode kept after the player (see ModeSyncManager#keepMode), the display in it, the window asks for that mode: released
     * to none, the player came back asking for none, and the display went to the system's mode and back to the video's, two blank
     * switches.
     *
     * @return true if the window asked for another mode: it's taken back once the window has been laid out
     */
    fun releaseMode(activity: Activity?): Boolean {
        if (activity == null) {
            return false
        }

        val window = activity.getWindow()
        val keptMode = ModeSyncManager.instance().getKeptMode()
        val keptModeId = if (keptMode != null) UhdHelper.findListedModeId(activity, keptMode) else 0
        val released = if (keptModeId != 0) {
            UhdHelper.setWindowMode(window, keptModeId)
        } else {
            UhdHelper.clearPreferredDisplayModeId(window)
        }

        // Cancel any pending switch even if window attributes haven't been written yet (e.g. Fire TV interstitial overlay)
        syncHelper.cancelPendingSwitch()

        if (!released) {
            return false
        }

        Log.d(TAG, String.format("Released the display mode of %s", activity.javaClass.simpleName))

        return true
    }

    fun setListener(listener: AutoFrameRateListener?) {
        this.listener = listener
        syncHelper.setListener(listener)
    }

    fun isFpsCorrectionEnabled(): Boolean = isFpsCorrectionEnabled

    fun setFpsCorrectionEnabled(enabled: Boolean) {
        isFpsCorrectionEnabled = enabled
    }

    fun setDoubleRefreshRateEnabled(enabled: Boolean) {
        syncHelper.setDoubleRefreshRateEnabled(enabled)
    }

    fun setSkip24RateEnabled(enabled: Boolean) {
        syncHelper.setSkip24RateEnabled(enabled)
    }

    private fun resetStats() {
        syncHelper.resetStats()
    }

    private fun correctFrameRate(format: FormatItem): Float =
        getPlayFrameRate(format.frameRate, format.measuredFrameRate, isFpsCorrectionEnabled)

    private fun setContext(context: Context?) {
        syncHelper.setContext(context)
    }

    /**
     * The display goes back to the system's mode by itself: the player left, or the mode kept after it let go (see
     * DisplaySyncHelper#onDisplayGoingBack)
     */
    fun onDisplayGoingBack() {
        syncHelper.onDisplayGoingBack()
    }

    companion object {
        private const val TAG = "AutoFrameRateHelper"

        private var instance: AutoFrameRateHelper? = null

        /**
         * The fps correction's: the exact NTSC rates (e.g. 24000/1001), not 23.97. The debug overlay checks the display's 23.976 Hz
         * against it (see AfrStatus#describeMatch), and 23.97 on 23.976 Hz was a frame repeated each 167 s. The mode picked is the
         * same (see DisplaySyncHelper#toRateKey).
         */
        private val FRAME_RATE_MAPPING = hashMapOf(
            24f to UhdHelper.NTSC_24,
            30f to UhdHelper.NTSC_30,
            // As CUT_RATE_MAPPING has 47
            48f to UhdHelper.NTSC_48,
            60f to UhdHelper.NTSC_60
        )

        /**
         * The NTSC rates YouTube tells as their whole number cut down: 23, 29, 47 or 59 fps for 23.976, 29.97, 47.952 or 59.94. No
         * video plays at those, so with the fps correction off too (see toExactFrameRate).
         */
        private val CUT_RATE_MAPPING = hashMapOf(
            23f to UhdHelper.NTSC_24,
            29f to UhdHelper.NTSC_30,
            47f to UhdHelper.NTSC_48,
            59f to UhdHelper.NTSC_60
        )

        /**
         * A rate timed from the frames is the format's this near its at most: 59.94 against 60 is 0.1% (see getPlayFrameRate)
         */
        private const val MAX_MEASURED_ERROR = 0.002f

        @JvmStatic
        fun instance(context: Context?): AutoFrameRateHelper {
            val current = instance ?: AutoFrameRateHelper(context).also { instance = it }

            if (context != null) {
                current.setContext(context)
            }

            return current
        }

        /**
         * Forgets the instance, and with it what was read of the display (its modes, the failed switches) and the settings given: for
         * tests, which share it otherwise
         */
        @VisibleForTesting
        @JvmStatic
        fun resetInstance() {
            instance = null
            // FIX: the default mode's size read with them (see UhdHelper#setDefaultModeSize): it was left to the next tests
            UhdHelper.resetDefaultModeSize()
        }

        /**
         * The format's frame rate, the NTSC one if YouTube tells it cut down (see CUT_RATE_MAPPING), e.g. 59.94 for 59.<br></br>
         * FIX: 59 fps got no mode, only 23 fps was taken as 23.976 (see DisplaySyncHelper#toRateKey): the AFR wasn't engaged, and the
         * debug overlay told 59 fps on 60 Hz as judder.
         */
        @JvmStatic
        fun toExactFrameRate(frameRate: Float): Float = CUT_RATE_MAPPING[frameRate] ?: frameRate

        /**
         * The frame rate the AFR takes the video to play at: the format's (see toExactFrameRate), corrected if the user turned the fps
         * correction on (see PlayerData#isAfrFpsCorrectionEnabled), e.g. 30 to 29.97. Without an instance: for the debug overlay.
         */
        @JvmStatic
        fun getCorrectedFrameRate(frameRate: Float, isFpsCorrectionEnabled: Boolean): Float {
            val exactRate = toExactFrameRate(frameRate)

            return if (isFpsCorrectionEnabled && FRAME_RATE_MAPPING.containsKey(exactRate)) {
                FRAME_RATE_MAPPING.getValue(exactRate)
            } else {
                exactRate
            }
        }

        /**
         * The frame rate the video plays at: the one timed from its frames if it's the format's (see FrameRateMeter), e.g. 60 or 59.94
         * for 60, else the format's, corrected if the user turned the fps correction on (see getCorrectedFrameRate). Without an
         * instance: for the debug overlay.<br></br>
         * FIX: YouTube tells 59.94 and 60 as 60 alike: the fps correction played a true 60 at 59.94 Hz, without it a 59.94 played at 60
         * Hz, and either repeated or skipped a frame every 16.7 s.
         */
        @JvmStatic
        fun getPlayFrameRate(frameRate: Float, measuredFrameRate: Float, isFpsCorrectionEnabled: Boolean): Float {
            val exactRate = toExactFrameRate(frameRate)

            // Of another rate: of another format, not this one (e.g. 30 for 60)
            if (measuredFrameRate > 0 && abs(measuredFrameRate - exactRate) <= exactRate * MAX_MEASURED_ERROR) {
                return measuredFrameRate
            }

            return getCorrectedFrameRate(frameRate, isFpsCorrectionEnabled)
        }
    }
}
