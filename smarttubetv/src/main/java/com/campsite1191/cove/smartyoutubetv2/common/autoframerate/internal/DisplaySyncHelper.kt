package com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.view.Window
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs
import java.util.TreeSet
import java.util.function.Predicate
import kotlin.math.abs
import kotlin.math.max

// Source: https://developer.amazon.com/docs/fire-tv/4k-apis-for-hdmi-mode-switch.html#amazonextension

open class DisplaySyncHelper(givenContext: Context?) : UhdHelperListener {
    private var appContext: Context? = null

    init {
        if (givenContext != null) {
            appContext = givenContext.applicationContext
        }
    }

    private var displaySyncInProgress = false
    private var uhdHelper: UhdHelper? = null
    var originalMode: Mode? = null
        private set

    /**
     * The mode the app last switched the display to, other than the original (see saveOriginalState), null if none
     */
    private var lastSwitchedMode: Mode? = null

    /**
     * When the display last started back to the original mode, 0 if never: the player left or the mode kept after it let go (see
     * onDisplayGoingBack), the display going back by itself, or the app asked for it (see restoreState). See saveOriginalState.
     */
    private var goingBackMs = 0L

    /**
     * The mode syncDisplayMode last asked for a video. Not a restore's (see restoreState): requestedMode is the one asked last, of
     * either, and it's what a switch reported is checked against.
     */
    var newMode: Mode? = null
        private set

    /**
     * The mode the display was last asked to switch to (a video's or the original one), to check the switch the display reports
     */
    private var requestedMode: Mode? = null

    // switch not only framerate but resolution too
    private var isResolutionSwitchEnabled = false
    private var isDoubleRefreshRateEnabled = true
    private var isSkip24RateEnabled = false
    private var modeLength = -1
    private var listener: AutoFrameRateListener? = null

    /**
     * The switches not made, by mode (size and rate, see toKey): till the app restarts or the display's modes change (e.g. another
     * TV), see checkModesChanged
     */
    private val failedSwitches = HashMap<String, Int>()

    /**
     * The refresh rates the user skips, in thousandths of Hz (see setSkippedRefreshRates)
     */
    private val skippedRates = ArrayList<Int>()

    /**
     * The display's modes the failed switches are of (see checkModesChanged)
     */
    private var modesSignature: String? = null

    /**
     * The display's modes as last read (see supportsDisplayModeChangeComplex), null if none read: as [modesSignature], without the
     * failed switches forgotten with it
     */
    private var readModesSignature: String? = null

    interface AutoFrameRateListener {
        /**
         * @param seamless the display switches to it without a blank screen (see UhdHelper#isSeamlessSwitch), e.g. HDMI QMS
         */
        fun onModeStart(newMode: Mode, seamless: Boolean)
        fun onModeError(newMode: Mode?)

        /**
         * No switch is made for the video
         *
         * @param reason why, for the debug overlay (see AfrStatus), short: e.g. "no mode for 24 fps (50, 60 Hz)"
         */
        fun onModeCancel(reason: String)

        /**
         * The end of a mode switch
         *
         * @param reported the display reported it, false if it was found made once the wait for it timed out (see UhdHelper)
         */
        fun onModeEnd(reported: Boolean)
    }

    @VisibleForTesting
    protected open fun getTimeMs(): Long = SystemClock.uptimeMillis()

    private fun filterSameResolutionModes(oldModes: Array<Mode>, currentMode: Mode?): List<Mode> {
        if (currentMode == null) {
            return emptyList()
        }

        val newModes = ArrayList<Mode>()

        for (mode in oldModes) {
            if (mode.physicalHeight == currentMode.physicalHeight && mode.physicalWidth == currentMode.physicalWidth) {
                newModes.add(mode)
            }
        }

        return newModes
    }

    /**
     * Filter out modes that has same width.<br></br>
     * Reverse order is important because of later mapping by fps in other method.
     */
    private fun filterModesByWidth(allModes: Array<Mode>, videoWidth: Int): ArrayList<Mode> {
        val newModes = ArrayList<Mode>()

        if (videoWidth == -1) {
            return newModes
        }

        // Reverse order. It's important because of later mapping by fps.
        allModes.sortWith(Comparator { mode1, mode2 -> mode2.physicalWidth - mode1.physicalWidth })

        for (mode in allModes) {
            val width = mode.physicalWidth

            // Use with caution. Non strict match. E.g. 1440p will match 1440p and up
            if (width >= videoWidth - 100) {
                newModes.add(mode)
            }

            // Strict match
            //if (Math.abs(width - videoWidth) < 100) {
            //    newModes.add(mode);
            //}
        }

        if (newModes.isEmpty()) {
            Log.i(TAG, "MODE CANDIDATES NOT FOUND!! Old modes: ${allModes.toList()}")
        } else {
            Log.i(TAG, "FOUND MODE CANDIDATES! New modes: $newModes")
        }

        return newModes
    }

    protected fun findCloserMode(modes: Array<Mode>?, videoFramerate: Float): Mode? {
        if (modes == null) {
            return null
        }

        return findCloserMode(modes.toList(), videoFramerate, null)
    }

    /**
     * The mode for the video's frame rate: the first refresh rate related to it (see getRateMapping) that a mode has. Of the related
     * rates that show its frames as evenly, one the display switches to seamlessly goes first (see isSeamless).<br></br>
     * FIX: rates were matched by their hundredths cut off, so the 47.952 Hz of a display (48000/1001) was 4795, never the 4794 asked
     * for 23.976 fps, and the video was played at 48 Hz, one frame dropped each 42 s. The same for 49.95 Hz, and for a 24 Hz mode
     * reported as 23.999998 Hz (2399). They're matched within [UhdHelper.RATE_TOLERANCE] instead.<br></br>
     * FIX: not for one that shows each frame fewer times: with the double refresh rate on, 23.976 fps was played at 23.976 Hz, seamless
     * or the display's mode (e.g. kept from the video before), rather than 47.952 Hz. The double rate goes first (see getRepeats).<br></br>
     * FIX: a rate that shows the frames evenly goes before an earlier one that doesn't (see MATCH_TOLERANCE): with the double refresh
     * rate on and no 47.952 Hz mode, 23.976 fps was played at 48 Hz, a frame dropped each 42 s, rather than 23.976 Hz.
     *
     * @param isSeamless whether the display switches to a mode seamlessly, null if not known
     */
    @VisibleForTesting
    fun findCloserMode(modes: List<Mode>, videoFramerate: Float, isSeamless: Predicate<Mode>?): Mode? {
        val relatedRates = getRateMapping()

        val myRate = toRateKey(relatedRates, videoFramerate)
        val rates = relatedRates[myRate] ?: return null

        val videoRate = toRefreshRate(myRate)
        val found = ArrayList<Mode>()
        var firstIndex = -1
        var firstError = 0f

        for (rate in rates) {
            val mode = findModeByRate(modes, toRefreshRate(rate)) ?: continue

            val error = getCadenceError(mode.refreshRate, videoRate)

            if (firstIndex == -1 || (firstError >= MATCH_TOLERANCE && error < MATCH_TOLERANCE)) {
                firstIndex = found.size
                firstError = error
            }

            found.add(mode)
        }

        if (firstIndex == -1) {
            return null
        }

        val first = found[firstIndex]

        if (isSeamless == null || isSeamless.test(first)) {
            return first
        }

        val firstRepeats = getRepeats(first.refreshRate, videoRate)

        for (mode in found.subList(firstIndex + 1, found.size)) {
            if (getCadenceError(mode.refreshRate, videoRate) <= firstError + CADENCE_ERROR_TOLERANCE &&
                getRepeats(mode.refreshRate, videoRate) >= firstRepeats && isSeamless.test(mode)
            ) {
                Log.i(TAG, "Seamless mode $mode instead of $first")
                return mode
            }
        }

        return first
    }

    /**
     * The key of getRateMapping for the frame rate: the one of the same rate, e.g. 2397 for 23.976 or 23.97 (the frame rate correction),
     * otherwise its hundredths, 23.xx being 23.976
     */
    private fun getRateMapping(): HashMap<Int, IntArray> =
        if (isDoubleRefreshRateEnabled) getDoubleRateMapping() else getSingleRateMapping()

    private fun getSingleRateMapping(): HashMap<Int, IntArray> {
        val relatedRates = HashMap<Int, IntArray>()
        relatedRates[1500] = intArrayOf(3000, 6000, 2997, 5994)
        relatedRates[2397] = intArrayOf(2397, 2400, 3000, 6000)
        relatedRates[2400] = intArrayOf(2400, 2397, 3000, 6000)
        // FIX: as the double rate mapping has them: 24.975 and 49.95 fps (see toRefreshRate) had none, and 59.94 fps no 29.97 Hz
        relatedRates[2497] = intArrayOf(2497, 2500, 4994, 5000)
        relatedRates[2500] = intArrayOf(2500, 5000)
        relatedRates[2997] = intArrayOf(2997, 5994, 3000, 6000)
        relatedRates[3000] = intArrayOf(3000, 6000, 2997, 5994)
        relatedRates[4794] = intArrayOf(4794, 4800)
        relatedRates[4800] = intArrayOf(4800, 4794)
        relatedRates[4994] = intArrayOf(4994, 5000, 2497, 2500)
        relatedRates[5000] = intArrayOf(5000, 2500)
        relatedRates[5994] = intArrayOf(5994, 6000, 2997, 3000)
        relatedRates[6000] = intArrayOf(6000, 5994, 3000)
        return relatedRates
    }

    /**
     * ExoPlayer reports wrong for 60 and 30 fps formats.<br></br>
     * Do workarounds: 60 => 59.94, 30 => 59.94
     */
    private fun getDoubleRateMapping(): HashMap<Int, IntArray> {
        val relatedRates = HashMap<Int, IntArray>()
        relatedRates[1500] = intArrayOf(6000, 3000, 5994, 2997)
        relatedRates[2397] = intArrayOf(4794, 4800, 2397, 2400)
        relatedRates[2400] = intArrayOf(4800, 2400, 4794, 2397)
        relatedRates[2497] = intArrayOf(4994, 5000, 2497, 2500)
        relatedRates[2500] = intArrayOf(5000, 2500)
        relatedRates[2997] = intArrayOf(5994, 6000, 2997, 3000)
        relatedRates[3000] = intArrayOf(6000, 3000, 5994, 2997)
        relatedRates[4794] = intArrayOf(4794, 4800)
        relatedRates[4800] = intArrayOf(4800, 4794)
        relatedRates[4994] = intArrayOf(4994, 5000, 2497, 2500)
        relatedRates[5000] = intArrayOf(5000, 2500)
        relatedRates[5994] = intArrayOf(5994, 6000, 2997, 3000)
        relatedRates[6000] = intArrayOf(6000, 5994, 3000)
        return relatedRates
    }

    fun supportsDisplayModeChangeComplex(): Boolean {
        if (appContext == null) {
            return false
        }

        if (modeLength == -1) {
            val supportedModes: Array<Mode>? = getUhdHelper()?.supportedModes

            modeLength = supportedModes?.size ?: 0
            val signature = supportedModes?.let { toSignature(it) }

            if (signature != null) {
                readModesSignature = signature
            }
        }

        return modeLength >= 1 && supportsDisplayModeChange()
    }

    fun displayModeSyncInProgress(): Boolean = displaySyncInProgress

    override fun onModeChanged(mode: Mode?) {
        displaySyncInProgress = false

        // FIX: the original mode restored was checked against the video's (newMode), so its switch was an error
        val requestedMode = requestedMode

        if (requestedMode == null) {
            Log.d(TAG, "Ignore mode change. AFR isn't activated.")
            notifyModeEnd(mode != null)
            return
        }

        val uhdHelper = getUhdHelper()
        val currentMode = uhdHelper?.getCurrentMode()

        if (currentMode == null) {
            Log.e(TAG, "Mode change failure. Internal error occurred.")
            notifyModeCancel("current mode unknown")
            return
        } else {
            // The same size and rate under another id is the mode asked for too (see UhdHelper#isSameMode)
            if (currentMode.modeId != requestedMode.modeId && !UhdHelper.isSameMode(currentMode, requestedMode)) {
                Log.e(
                    TAG,
                    String.format(
                        "Mode change failure. Current mode id is %s. Expected mode id is %s",
                        currentMode.modeId, requestedMode.modeId
                    )
                )

                val modes = uhdHelper?.supportedModes ?: emptyArray()

                if (findListedMode(modes, requestedMode) == null) {
                    // Refused before any switch: the display doesn't list it (any more)
                    notifyModeCancel(UhdHelper.toShortResolution(requestedMode) + " not listed")
                    return
                }

                // Timed out, still in another mode: not made. FIX: not the display's refusal when the player wasn't shown (e.g. Home
                // with background playback: Android doesn't switch for a window not shown), nor for the original mode (a switch back,
                // a mode the display was in): neither counted (it would be skipped for the videos that need it), nor told as failed
                // and paused for (see AutoFrameRateController#onModeError), but as no switch.
                if (mode == null && uhdHelper?.isTargetWindowShown() == false) {
                    notifyModeCancel("player hidden")
                    return
                }

                if (mode == null && UhdHelper.isSameMode(requestedMode, originalMode)) {
                    // Not a restore only: a video's mode may be the original's size and rate (e.g. 60 fps after a 24 fps video)
                    notifyModeCancel("original mode not made")
                    return
                }

                if (mode == null) {
                    checkModesChanged(modes)
                    val key = toKey(requestedMode)
                    val failures = failedSwitches[key]
                    failedSwitches[key] = if (failures != null) failures + 1 else 1
                }

                listener?.onModeError(requestedMode)
            } else {
                Log.d(TAG, "Mode changed successfully")
                failedSwitches.remove(toKey(requestedMode))
                lastSwitchedMode = if (UhdHelper.isSameMode(requestedMode, originalMode)) null else requestedMode
            }
        }

        notifyModeEnd(mode != null)
    }

    private fun notifyModeEnd(reported: Boolean) {
        listener?.onModeEnd(reported)
    }

    fun syncDisplayMode(window: Window?, videoWidth: Int, videoFramerate: Float): Boolean =
        syncDisplayMode(window, videoWidth, videoFramerate, false)

    /**
     * Tries to find best suited display params for the video
     * @param window window object
     * @param videoWidth width of the video material
     * @param videoFramerate framerate of the video
     */
    fun syncDisplayMode(window: Window?, videoWidth: Int, videoFramerate: Float, force: Boolean): Boolean {
        if (supportsDisplayModeChange() && videoWidth >= 10) {
            val uhdHelper = getUhdHelper()

            if (uhdHelper == null || window == null) {
                notifyModeCancel("no window")
                return false
            }

            val modes = uhdHelper.supportedModes

            Log.d(TAG, "Modes supported by device:")
            Log.d(TAG, modes.toList().toString())

            val currentMode = uhdHelper.getCurrentMode()
            val closerMode = findMode(modes, currentMode, videoWidth, videoFramerate)

            if (closerMode == null) {
                val msg = "Could not find closer refresh rate for ${videoFramerate}fps"
                Log.i(TAG, msg)

                // FIX: a mode left on the window from before (e.g. the previous video's, asked for before Next) took the display there
                // under this video, with nothing waiting for it
                if (currentMode != null) {
                    keepCurrentMode(window, uhdHelper, currentMode)
                }

                if (modes.size == 1) { // notify tvQuickActions or other related software
                    listener?.onModeError(null)
                } else {
                    notifyModeCancel(describeNoMode(videoFramerate, getCandidateModes(modes, currentMode, videoWidth)))
                }
                return false
            }

            Log.i(TAG, "Found closer mode: $closerMode for fps $videoFramerate")
            Log.i(TAG, "Current mode: $currentMode")

            if (!force && closerMode == currentMode) {
                val unskippedMode = findMode(modes, currentMode, videoWidth, videoFramerate, false, true)

                if (unskippedMode != null && unskippedMode != currentMode) {
                    // FIX: kept only as the video's mode is skipped (see FAILED_SWITCHES_TO_SKIP): the window isn't pointed back to the
                    // mode reported, as the display may be in the one asked for and report the other (it was counted as not made)
                    // FIX: only if the window asks for the mode skipped: another one (e.g. the previous video's, asked for before Next) took
                    // the display there under this video, with nothing waiting for it
                    Log.i(TAG, "Mode skipped: $unskippedMode")

                    if (window.attributes.preferredDisplayModeId == unskippedMode.modeId) {
                        uhdHelper.cancelPendingSwitch()
                        displaySyncInProgress = false
                    } else {
                        keepCurrentMode(window, uhdHelper, currentMode)
                    }

                    notifyModeCancel(describeKeptForSkipped(currentMode, videoFramerate, modes, videoWidth))
                    return false
                }

                Log.i(TAG, "Do not need to change mode.")
                keepCurrentMode(window, uhdHelper, closerMode)
                // FIX: the video's mode, made without a switch asked for (e.g. by the system for the surface's frame rate, seamless on HDMI
                // QMS): the window asks for it, as for one asked for, and it's the one switched to (see saveOriginalState)
                if (originalMode != null && !UhdHelper.isSameMode(closerMode, originalMode)) {
                    UhdHelper.pinPreferredDisplayModeId(window, closerMode.modeId)
                    lastSwitchedMode = closerMode
                }
                notifyModeCancel(describeKept(closerMode, videoFramerate, modes, videoWidth))
                return false
            }

            val seamless = uhdHelper.isSeamlessSwitch(closerMode)
            newMode = closerMode
            requestedMode = closerMode
            // FIX: as it's asked for, not once made: the player left during the switch (its report never came), and opened again while the
            // display was still in it or going back, saved it as the original (see saveOriginalState), a restore to it after each video
            if (!UhdHelper.isSameMode(closerMode, originalMode)) {
                lastSwitchedMode = closerMode
            }

            if (!force && uhdHelper.isSwitchPending(window, closerMode.modeId)) {
                // Asked for already (e.g. by the previous video): the switch in progress calls back once it's reported
                Log.i(TAG, "Mode switch is already in progress.")
            } else {
                uhdHelper.setPreferredDisplayModeId(window, closerMode.modeId, true)
            }

            displaySyncInProgress = true

            listener?.onModeStart(closerMode, seamless)

            return true
        }

        return false
    }

    /**
     * The display is in the mode wanted: a switch to another one that's in progress is called off, and a mode left on the window from
     * before (e.g. the previous video's) doesn't take the display elsewhere once the window is laid out
     */
    private fun keepCurrentMode(window: Window, uhdHelper: UhdHelper, currentMode: Mode) {
        uhdHelper.cancelPendingSwitch()
        displaySyncInProgress = false
        UhdHelper.updatePreferredDisplayModeId(window, currentMode.modeId)
    }

    private fun notifyModeCancel(reason: String) {
        listener?.onModeCancel(reason)
    }

    /**
     * Why the mode the display is in is kept for the video, short: e.g. "3840x2160@48 matches 24 fps". It shows the frames evenly,
     * the user skips 24 fps, or no mode offered does better.
     */
    private fun describeKept(mode: Mode, videoFramerate: Float, modes: Array<Mode>, videoWidth: Int): String {
        if (getCadenceError(mode.refreshRate, videoFramerate) < MATCH_TOLERANCE) {
            return UhdHelper.toShortResolution(mode) + " matches " + UhdHelper.formatRate(videoFramerate) + " fps"
        }

        if (isSkip24(videoFramerate, mode)) {
            return "Skip 24 fps on"
        }

        return describeNoMode(videoFramerate, getCandidateModes(modes, mode, videoWidth))
    }

    /**
     * The mode the display is in kept as the video's mode is skipped (see FAILED_SWITCHES_TO_SKIP). FIX: one that shows the frames
     * evenly is told as kept, e.g. "3840x2160@23.976 matches 23.976 fps (failed: 3840x2160@47.952)": it was "no mode for 23.976 fps".
     */
    private fun describeKeptForSkipped(mode: Mode, videoFramerate: Float, modes: Array<Mode>, videoWidth: Int): String {
        if (getCadenceError(mode.refreshRate, videoFramerate) < MATCH_TOLERANCE) {
            val skipped = describeSkipped()
            return describeKept(mode, videoFramerate, modes, videoWidth) +
                (if (skipped.isEmpty()) "" else " (" + skipped.substring(2) + ")")
        }

        return describeNoMode(videoFramerate, getCandidateModes(modes, mode, videoWidth))
    }

    /**
     * E.g. "no mode for 24 fps (50, 60 Hz; failed: 3840x2160@24)": the rates the display has, and the modes skipped
     */
    private fun describeNoMode(videoFramerate: Float, candidates: List<Mode>): String =
        "no mode for " + UhdHelper.formatRate(videoFramerate) + " fps (" + describeRates(candidates) + describeSkipped() + ")"

    /**
     * The mode syncDisplayMode would ask for the video, null if none
     */
    fun getTargetMode(videoWidth: Int, videoFramerate: Float): Mode? =
        getTargetMode(videoWidth, videoFramerate, true)

    /**
     * @param withoutSkippedRates false for the mode it would ask for if the user skipped no refresh rate (see setSkippedRefreshRates)
     */
    fun getTargetMode(videoWidth: Int, videoFramerate: Float, withoutSkippedRates: Boolean): Mode? {
        val uhdHelper = getUhdHelper() ?: return null

        if (!supportsDisplayModeChange() || videoWidth < 10) {
            return null
        }

        val currentMode = uhdHelper.getCurrentMode()

        return findMode(uhdHelper.supportedModes, currentMode, videoWidth, videoFramerate, true, withoutSkippedRates)
    }

    /**
     * The mode the display is in, null if not known
     */
    fun getCurrentMode(): Mode? = getUhdHelper()?.getCurrentMode()

    private fun findMode(modes: Array<Mode>, currentMode: Mode?, videoWidth: Int, videoFramerate: Float): Mode? =
        findMode(modes, currentMode, videoWidth, videoFramerate, true, true)

    /**
     * @param withoutFailed without the modes the display didn't switch to (see removeSkipped)
     * @param withoutSkippedRates without the refresh rates the user skips (see setSkippedRefreshRates)
     */
    private fun findMode(
        modes: Array<Mode>,
        currentMode: Mode?,
        videoWidth: Int,
        videoFramerate: Float,
        withoutFailed: Boolean,
        withoutSkippedRates: Boolean
    ): Mode? {
        val resultModes = getCandidateModes(modes, currentMode, videoWidth, withoutFailed, withoutSkippedRates)
        val skipFps = isSkip24(videoFramerate, currentMode)

        val uhdHelper = getUhdHelper()
        // The first rate for the video that's seamless (e.g. 30 Hz for 30 fps, as before). With the double refresh rate on, the mode
        // the display is in counts as one: a rate that isn't seamless gives way to the mode the display is in, or a seamless one, if
        // they show the frames as evenly and as many times (see findCloserMode): 47.952 Hz not to 23.976 Hz.
        // FIX: not with it off: 30 fps on 60 Hz stayed at 60 Hz, as the single rate mapping has 60 Hz for 30 fps too. With it off the
        // video's own rate goes first, as before, unless another is seamless (e.g. HDMI QMS). FIX: the mode the display is in isn't
        // one then: Android 12+ says it's seamless (nothing to switch, see UhdHelper#isSeamlessSwitch), and it went first all the same.
        var isSeamless: Predicate<Mode>? = null

        if (uhdHelper != null) {
            val seamless = uhdHelper.seamlessSwitchTest
            isSeamless = if (isDoubleRefreshRateEnabled) {
                Predicate { mode -> UhdHelper.isSameMode(mode, currentMode) || seamless.test(mode) }
            } else {
                Predicate { mode -> !UhdHelper.isSameMode(mode, currentMode) && seamless.test(mode) }
            }
        }

        val rate = if (skipFps) getSkip24RefreshRate(currentMode) else videoFramerate

        // FIX: the first rate for the video is the mode the display is in: no switch. With the double refresh rate off, the seamless test
        // above leaves that mode out, so another seamless one took its place, and back for the next video (30 fps: 30 Hz, 60 Hz, 30 Hz).
        if (UhdHelper.isSameMode(findCloserMode(resultModes, rate, null), currentMode)) {
            return currentMode
        }

        val closerMode = findCloserMode(resultModes, rate, isSeamless)

        // The mode the display is in rather than another of the same size and rate (a mode listed twice): no switch
        return if (UhdHelper.isSameMode(closerMode, currentMode)) currentMode else closerMode
    }

    /**
     * The modes the video's is picked from: of the video's size or bigger with the resolution switch, else of the display's
     */
    private fun getCandidateModes(modes: Array<Mode>, currentMode: Mode?, videoWidth: Int): List<Mode> =
        getCandidateModes(modes, currentMode, videoWidth, true, true)

    private fun getCandidateModes(
        modes: Array<Mode>,
        currentMode: Mode?,
        videoWidth: Int,
        withoutFailed: Boolean,
        withoutSkippedRates: Boolean
    ): List<Mode> {
        checkModesChanged(modes)
        var resultModes: List<Mode> = ArrayList()

        if (isResolutionSwitchEnabled) {
            resultModes = filterModesByWidth(modes, max(videoWidth, HD))
            resultModes = removeSkipped(resultModes, currentMode, withoutFailed, withoutSkippedRates)
        }

        val needResolutionSwitch = resultModes.isNotEmpty()

        Log.i(TAG, "Need resolution switch: $needResolutionSwitch")

        if (!needResolutionSwitch) {
            resultModes = filterSameResolutionModes(modes, currentMode)
            resultModes = removeSkipped(resultModes, currentMode, withoutFailed, withoutSkippedRates)
        }

        return resultModes
    }

    /**
     * Without the modes the display didn't switch to (see FAILED_SWITCHES_TO_SKIP), except the one it's in: it works. Without the
     * refresh rates the user skips (see setSkippedRefreshRates), the one it's in too: as if the display didn't have them.
     */
    private fun removeSkipped(
        modes: List<Mode>,
        currentMode: Mode?,
        withoutFailed: Boolean,
        withoutSkippedRates: Boolean
    ): List<Mode> {
        val removeFailed = withoutFailed && failedSwitches.isNotEmpty()
        val removeSkippedRates = withoutSkippedRates && skippedRates.isNotEmpty()

        if (!removeFailed && !removeSkippedRates) {
            return modes
        }

        val result = ArrayList<Mode>()

        for (mode in modes) {
            if (removeSkippedRates && UhdHelper.isListedRate(mode.refreshRate, skippedRates)) {
                Log.i(TAG, "Skipped $mode: the user skips its refresh rate")
            } else if (removeFailed && isSkipped(mode) && !UhdHelper.isSameMode(mode, currentMode)) {
                Log.i(TAG, "Skipped $mode: the display didn't switch to it before")
            } else {
                result.add(mode)
            }
        }

        return result
    }

    private fun isSkipped(mode: Mode): Boolean {
        val failures = failedSwitches[toKey(mode)]
        return failures != null && failures >= FAILED_SWITCHES_TO_SKIP
    }

    /**
     * The modes skipped (see removeSkipped), e.g. "; failed: 3840x2160@24". Empty if none.
     */
    private fun describeSkipped(): String {
        val skipped = TreeSet<String>()

        for (entry in failedSwitches.entries) {
            if (entry.value >= FAILED_SWITCHES_TO_SKIP) {
                skipped.add(entry.key)
            }
        }

        return if (skipped.isEmpty()) "" else "; failed: " + TextUtils.join(", ", skipped)
    }

    /**
     * The failed switches are forgotten when the display's modes change: another TV, or the same with other settings, may switch.
     * FIX: not for no modes: a read that failed (see UhdHelper#getSupportedModes, e.g. during an HDMI renegotiation) forgot them all,
     * and the next videos waited for the timeout again.
     */
    private fun checkModesChanged(modes: Array<Mode>) {
        val signature = toSignature(modes) ?: return

        if (signature != modesSignature) {
            modesSignature = signature
            failedSwitches.clear()
        }
    }

    /**
     * The display's modes as last read (see toSignature), null if none read
     */
    fun getModesSignature(): String? = readModesSignature

    /**
     * How long the switch asked for waits before it starts, in ms (see UhdHelper#getSwitchStartDelayMs)
     */
    fun getSwitchStartDelayMs(): Long = getUhdHelper()?.getSwitchStartDelayMs() ?: 0

    /**
     * The refresh rate a 24 fps video plays at with "Skip 24 fps" on: the original mode's. FIX: not the mode the display is in: after a
     * 25 fps video it stayed at 50 Hz, and turned on during a 24 fps one at 24 Hz.
     */
    private fun getSkip24RefreshRate(currentMode: Mode?): Float {
        val originalMode = originalMode
        return originalMode?.refreshRate ?: currentMode?.refreshRate ?: 0f
    }

    /**
     * The user skips 24 fps: the display plays it at the original mode's rate (see getSkip24RefreshRate)
     */
    private fun isSkip24(videoFramerate: Float, currentMode: Mode?): Boolean =
        // Rate boundaries slightly increased to perfect compare between two floats
        isSkip24RateEnabled && videoFramerate >= 23.96 && videoFramerate <= 24.98 && currentMode != null

    fun resetMode(window: Window?) {
        getUhdHelper()?.setPreferredDisplayModeId(window ?: return, 0, true)
    }

    /**
     * Lazy init of uhd helper.<br></br>
     * Convenient when user doesn't use a afr at all.
     * @return helper
     */
    protected open fun getUhdHelper(): UhdHelper? {
        val appContext = appContext
        if (uhdHelper == null && appContext != null) {
            uhdHelper = UhdHelper(appContext).also { it.registerModeChangeListener(this) }
        }

        return uhdHelper
    }

    fun saveOriginalState() {
        val mode = getCurrentMode()

        // FIX: the player opened again while the display is still going back from the last video's mode (1-2 s): that mode isn't the
        // original, the one before stays. FIX: not for good: once the display had its time to go back (see RESTORE_GUARD_MS) it's in
        // that mode for another reason (e.g. the user's new default), saved. Timed from the player left or the mode kept after it let
        // go, as the display goes back by itself then (no restore asked, see onDisplayGoingBack), or from the last restore asked: a
        // restore asked before, long ago, doesn't end it sooner.
        if (originalMode != null && lastSwitchedMode != null && UhdHelper.isSameMode(mode, lastSwitchedMode) &&
            !UhdHelper.isSameMode(mode, originalMode) &&
            goingBackMs > 0 && getTimeMs() - goingBackMs < RESTORE_GUARD_MS
        ) {
            Log.d(TAG, "Not saving mode: the display is still in the last one switched to, $mode")
            return
        }

        saveState(STATE_ORIGINAL)
    }

    fun restoreOriginalState(window: Window?, force: Boolean): Boolean = restoreState(window, STATE_ORIGINAL, force)

    /**
     * The display goes back to the system's mode by itself: the player left (its window going away), or the mode kept after it let go
     * (see ModeSyncManager#clearKeptMode). See saveOriginalState.
     */
    fun onDisplayGoingBack() {
        goingBackMs = getTimeMs()
    }

    /**
     * Whether restoreOriginalState would switch the display: it's in another mode than the original
     */
    fun isRestoreNeeded(): Boolean {
        val uhdHelper = getUhdHelper()

        val originalMode = originalMode
        if (originalMode == null || uhdHelper == null) {
            return false
        }

        val listedMode = findListedMode(uhdHelper.supportedModes, originalMode)
        val mode = uhdHelper.getCurrentMode()

        return listedMode != null && mode != null && listedMode != mode && !UhdHelper.isSameMode(listedMode, mode)
    }

    fun restoreOriginalState(window: Window?): Boolean = restoreOriginalState(window, false)

    private fun saveState(state: Int) {
        val mode = getCurrentMode()

        Log.d(TAG, "Saving mode: $mode")

        if (mode != null) {
            when (state) {
                STATE_ORIGINAL -> {
                    originalMode = mode
                    UhdHelper.setDefaultModeSize(mode)

                    AppPrefs.instance(appContext).setBootResolution(UhdHelper.toResolution(mode))
                }
            }
        }
    }

    private fun restoreState(window: Window?, state: Int, force: Boolean): Boolean {
        Log.d(TAG, "Beginning to restore state...")

        var modeTmp: Mode? = when (state) {
            STATE_ORIGINAL -> originalMode
            else -> null
        }

        if (modeTmp == null) {
            Log.d(TAG, "Can't restore state. Mode is null.")
            return false
        }

        val uhdHelper = getUhdHelper()

        if (uhdHelper == null || window == null) {
            return false
        }

        // FIX: the mode saved by its id: the display may give its modes other ids since (e.g. the HDMI link made again), and the id
        // asked for was refused, or another mode's. Found again by its size and rate.
        val listedMode = findListedMode(uhdHelper.supportedModes, modeTmp)

        if (listedMode == null) {
            Log.d(TAG, "Can't restore state. The display doesn't list $modeTmp any more.")
            notifyModeCancel("original " + UhdHelper.toShortResolution(modeTmp) + " not listed")
            return false
        }

        modeTmp = listedMode

        if (state == STATE_ORIGINAL) {
            originalMode = listedMode
        }

        val mode = uhdHelper.getCurrentMode()

        if (!force && (modeTmp == mode || UhdHelper.isSameMode(modeTmp, mode))) {
            Log.d(TAG, "Do not need to restore mode. Current mode is the same as new.")
            // FIX: a switch away in progress (e.g. the video left before it) is cancelled here: told, as syncDisplayMode does, or what
            // waits for it (see AutoFrameRateController#holdPlayback) waited for the timeout
            val wasSyncing = displaySyncInProgress
            // FIX: the mode the display is in, not the original's id: a mode listed twice switched to the other for nothing
            keepCurrentMode(window, uhdHelper, mode ?: return false)
            if (wasSyncing) {
                notifyModeCancel("in original mode")
            }
            return false
        }

        Log.d(TAG, "Restoring mode: $modeTmp")

        if (state == STATE_ORIGINAL) {
            goingBackMs = getTimeMs()
        }

        val seamless = uhdHelper.isSeamlessSwitch(modeTmp)
        requestedMode = modeTmp

        if (force || !uhdHelper.isSwitchPending(window, modeTmp.modeId)) {
            uhdHelper.setPreferredDisplayModeId(window, modeTmp.modeId, true)
        }

        displaySyncInProgress = true

        listener?.onModeStart(modeTmp, seamless)

        return true
    }

    fun resetStats() {
        modeLength = -1
    }

    fun setListener(listener: AutoFrameRateListener?) {
        this.listener = listener
    }

    /**
     * Set default mode to 1920x1080@50<br></br>
     * Because switch not work with some devices running at 60HZ. Like: UGOOS
     */
    fun applyModeChangeFix(window: Window?) {
        val originalMode = originalMode
        if (originalMode != null) {
            if (originalMode.refreshRate > 55) {
                setDefaultMode(window, originalMode.physicalWidth, 50f)
            } else {
                setDefaultMode(window, originalMode.physicalWidth, 60f)
            }
        } else {
            setDefaultMode(window, 1080, 50f)
        }
    }

    private fun setDefaultMode(window: Window?, width: Int, frameRate: Float) {
        // FIX: the mode for it, not newMode: with no switch needed (the display in it already) that was an earlier video's
        val defaultMode = getTargetMode(width, frameRate)
        syncDisplayMode(window, width, frameRate)

        if (defaultMode != null) {
            originalMode = defaultMode
            AppPrefs.instance(appContext).setBootResolution(UhdHelper.toResolution(originalMode))
        }
    }

    fun setResolutionSwitchEnabled(enabled: Boolean) {
        isResolutionSwitchEnabled = enabled
    }

    fun isResolutionSwitchEnabled(): Boolean = isResolutionSwitchEnabled

    fun setDoubleRefreshRateEnabled(enabled: Boolean) {
        isDoubleRefreshRateEnabled = enabled
    }

    fun setSkip24RateEnabled(enabled: Boolean) {
        isSkip24RateEnabled = enabled
    }

    /**
     * The refresh rates the user skips (see PlayerData#getAfrSkipRefreshRates), in thousandths of Hz: a video's mode isn't of one, the
     * next rate the display has for it is taken, as if the display didn't have them. The original mode is restored all the same.
     */
    fun setSkippedRefreshRates(ratesMilli: List<Int>?) {
        skippedRates.clear()

        if (ratesMilli != null) {
            skippedRates.addAll(ratesMilli)
        }
    }

    /**
     * FIX: a new UhdHelper was made each time (each video), while the last one went on waiting for its switch: its timeout, 15 s on,
     * ended the hold of whatever video was starting then, and a switch asked for while another was in progress wasn't seen as one.
     * It's made again only for another app context, which it's made with.
     */
    fun setContext(context: Context?) {
        if (context == null) {
            return
        }

        val newAppContext = context.applicationContext ?: context

        if (newAppContext != appContext) {
            uhdHelper?.cancelPendingSwitch()

            appContext = newAppContext
            uhdHelper = null // uhd helper uses context, so do re-init
        }
    }

    /**
     * Stops waiting for the switch in progress (e.g. the window's mode was taken back), without a callback
     */
    fun cancelPendingSwitch() {
        displaySyncInProgress = false

        uhdHelper?.cancelPendingSwitch()
    }

    companion object {
        private const val TAG = "DisplaySyncHelper"
        private const val STATE_ORIGINAL = 1
        private const val HD = 1200
        private const val FHD = 1900

        /**
         * Cadence errors closer than this are the same (see getCadenceError)
         */
        private const val CADENCE_ERROR_TOLERANCE = 0.0001f

        /**
         * The cadence error (see getCadenceError) under which the refresh rate is a whole multiple of the frame rate, and shows its frames
         * evenly: 23.976 fps on 24 Hz (0.001, a frame repeated every 42 s) is over it, 23.976 fps on 47.952 Hz (rounding only) under. The
         * debug overlay's too (see AfrStatus).
         */
        @JvmField
        val MATCH_TOLERANCE = 0.0002f

        /**
         * Switches to a mode the display lists but didn't make (still in another mode when the switch timed out) before a video's
         * switch skips it (see getCandidateModes)
         */
        @JvmField
        val FAILED_SWITCHES_TO_SKIP = 2

        /**
         * How long after the player left, or the switch back to the original was asked, the display is taken to be still going back (see
         * saveOriginalState): as long as a switch is waited for
         */
        @JvmField
        val RESTORE_GUARD_MS = UhdHelper.SET_MODE_TIMEOUT_DELAY_MS.toLong()

        /**
         * The key of getRateMapping for the frame rate: the one of the same rate, e.g. 2397 for 23.976 or 23.97 (the frame rate correction),
         * otherwise its hundredths, 23.xx being 23.976
         */
        private fun toRateKey(relatedRates: HashMap<Int, IntArray>, frameRate: Float): Int {
            for (key in relatedRates.keys) {
                if (UhdHelper.isSameRate(toRefreshRate(key), frameRate)) {
                    return key
                }
            }

            var myRate = (frameRate * 100.0F).toInt()

            if (myRate in 2300..2399) {
                myRate = 2397
            }

            return myRate
        }

        /**
         * The refresh rate in Hz of a getRateMapping one: the NTSC ones are 1000/1001 of the whole one, e.g. 2397 is 24000/1001
         */
        @VisibleForTesting
        @JvmStatic
        fun toRefreshRate(rate: Int): Float = when (rate) {
            2397 -> UhdHelper.NTSC_24
            2497 -> UhdHelper.NTSC_25
            2997 -> UhdHelper.NTSC_30
            4794 -> UhdHelper.NTSC_48
            4994 -> UhdHelper.NTSC_50
            5994 -> UhdHelper.NTSC_60
            else -> rate / 100f
        }

        /**
         * Of the modes with the refresh rate, the last: the modes of the resolution switch are sorted from the biggest (see
         * filterModesByWidth), so it's the closest to the video's
         */
        private fun findModeByRate(modes: List<Mode>, refreshRate: Float): Mode? {
            var result: Mode? = null

            for (mode in modes) {
                if (UhdHelper.isSameRate(mode.refreshRate, refreshRate)) {
                    result = mode
                }
            }

            return result
        }

        /**
         * How many times a refresh rate shows each frame of a frame rate: 2 for 47.952 Hz and 23.976 fps, 1 for 23.976 Hz
         */
        private fun getRepeats(refreshRate: Float, frameRate: Float): Int =
            if (frameRate > 0) Math.round(refreshRate / frameRate) else 0

        /**
         * How unevenly a refresh rate shows the frames of a frame rate: 0 when it's a multiple of it (e.g. 48 Hz for 24 fps), 0.001 for
         * 24 Hz and 23.976 fps (a frame dropped each 42 s), 0.17 for 60 Hz and 24 fps (3:2 pulldown)
         */
        @JvmStatic
        fun getCadenceError(refreshRate: Float, frameRate: Float): Float {
            if (frameRate <= 0) {
                return Float.MAX_VALUE
            }

            val ratio = refreshRate / frameRate
            val multiple = Math.round(ratio)

            if (multiple < 1) {
                return Float.MAX_VALUE
            }

            return abs(ratio - multiple) / multiple
        }

        /**
         * Utility method to check if device is Amazon Fire TV device
         * @return `true` true if device is Amazon Fire TV device.
         */
        @JvmStatic
        fun isAmazonFireTVDevice(): Boolean {
            val deviceName = Build.MODEL
            val manufacturerName = Build.MANUFACTURER
            return deviceName.startsWith("AFT") && "Amazon".equals(manufacturerName, ignoreCase = true)
        }

        /**
         * Check whether device supports mode change. Also shows toast if no
         * @return mode change supported
         */
        @JvmStatic
        fun supportsDisplayModeChange(): Boolean {
            var supportedDevice = true

            //We fail for following conditions
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
                supportedDevice = false
            } else {
                when (Build.VERSION.SDK_INT) {
                    Build.VERSION_CODES.LOLLIPOP, Build.VERSION_CODES.LOLLIPOP_MR1 -> {
                        if (!isAmazonFireTVDevice()) {
                            supportedDevice = false
                        }
                    }
                }
            }

            if (!supportedDevice) {
                Log.i(TAG, "Device doesn't support display mode change")
            }

            return supportedDevice
        }

        /**
         * The refresh rates of the modes, e.g. "23.976, 60.000 Hz"
         */
        @VisibleForTesting
        @JvmStatic
        fun describeRates(modes: List<Mode>): String {
            val rates = TreeSet<Float>()

            for (mode in modes) {
                rates.add(mode.refreshRate)
            }

            if (rates.isEmpty()) {
                return "no modes"
            }

            // The same rate reported twice (e.g. 24 and 23.999998) is written once
            val written = LinkedHashSet<String>()

            for (rate in rates) {
                written.add(UhdHelper.formatRate(rate))
            }

            return TextUtils.join(", ", written) + " Hz"
        }

        /**
         * The modes by their sizes and rates (see toKey), e.g. "[3840x2160@24, 3840x2160@60]": null for none
         */
        private fun toSignature(modes: Array<Mode>): String? {
            val keys = TreeSet<String>()

            for (mode in modes) {
                keys.add(toKey(mode))
            }

            return if (keys.isEmpty()) null else keys.toString()
        }

        /**
         * A mode by its size and rate, not its id: ids may be given again when the display's modes change
         */
        private fun toKey(mode: Mode): String =
            // to the thousandth: 24 and 23.976 apart, 24 and 23.999998 the same
            UhdHelper.toShortResolution(mode) ?: ""

        /**
         * The mode among the display's of the same size and rate, the same id first: ids may be given again when the display's modes
         * change (e.g. the HDMI link made again). Null if the display doesn't list it any more.
         */
        private fun findListedMode(modes: Array<Mode>, mode: Mode): Mode? {
            var sameMode: Mode? = null

            for (listed in modes) {
                if (!UhdHelper.isSameMode(listed, mode)) {
                    continue
                }

                if (listed.modeId == mode.modeId) {
                    return listed
                }

                if (sameMode == null) {
                    sameMode = listed
                }
            }

            return sameMode
        }
    }
}
