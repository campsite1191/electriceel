package com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.view.Display
import android.view.Window
import android.view.WindowManager
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplayHolder.Mode
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.Predicate
import kotlin.math.abs

// Source: https://developer.amazon.com/docs/fire-tv/4k-apis-for-hdmi-mode-switch.html#amazonextension

/**
 * UhdHelper is a convenience class to provide interfaces to query<br></br>
 * 1) Supported Display modes.<br></br>
 * 2) Get current display mode<br></br>
 * 3) Set preferred mode.
 */
open class UhdHelper(appContext: Context) {
    private val context: Context = appContext
    private var listener: UhdHelperListener? = null
    private val isSetModeInProgress = AtomicBoolean(false)
    private val workHandler = WorkHandler(Looper.getMainLooper())
    private val overlayStateChangeReceiver = OverlayStateChangeReceiver()
    private var isReceiversRegistered = false
    private val internalDisplay = DisplayHolder()
    private var showInterstitial = false
    private var isInterstitialFadeReceived = false

    /**
     * FIX: weak, not to keep the player's window, and its activity, after the player (this helper outlives it, see AutoFrameRateHelper)
     */
    private var targetWindow = WeakReference<Window>(null)
    private var currentOverlayStatus = 0

    /**
     * Amazon's overlay was asked for (see showOptimizingOverlay), and not taken down since
     */
    private var isOverlayShown = false
    private val displayManager: DisplayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var displayListener: DisplayManager.DisplayListener? = null

    private inner class WorkHandler(looper: Looper) : Handler(looper) {
        var requestedModeId = 0

        /**
         * Of [requestedModeId], null when not known
         */
        var requestedMode: Mode? = null
        private var callbackListener: UhdHelperListener? = null

        fun setExpectedMode(modeId: Int, mode: Mode?) {
            requestedModeId = modeId
            requestedMode = mode
        }

        fun setCallbackListener(listener: UhdHelperListener?) {
            callbackListener = listener
        }

        override fun handleMessage(msg: Message) {
            when (msg.what) {
                MODE_CHANGED_MSG -> {
                    val mode = getCurrentMode()
                    if (mode == null) {
                        Log.w(TAG, "Mode query returned null after onDisplayChanged callback")
                        return
                    }
                    // The requested size and rate under another id is the switch done too (DBRPJG76: none of 12 switches was reported
                    // as the id asked for, each start held 5.5 s)
                    val isExpected = mode.modeId == requestedModeId || isSameMode(mode, requestedMode)

                    if (isExpected) {
                        Log.i(TAG, "Callback for expected change Id= $requestedModeId")
                        maybeDoACallback(mode)
                        doPostModeSetCleanup()
                    } else {
                        Log.w(TAG, "Callback received but not expected mode. Mode= $mode expected= $requestedModeId")
                    }
                }
                MODE_CHANGE_TIMEOUT_MSG -> {
                    Log.i(TAG, "Time out without mode change")
                    maybeDoACallback(null)
                    doPostModeSetCleanup()
                }
                SEND_CALLBACK_WITH_SUPPLIED_RESULT -> {
                    maybeDoACallback(msg.obj as Mode?)
                    if (msg.arg1 == 1) {
                        doPostModeSetCleanup()
                    }
                }
                INTERSTITIAL_FADED_BROADCAST_MSG -> {
                    if (!isInterstitialFadeReceived) {
                        Log.i(TAG, "Broadcast for text fade received, Initializing the mode change.")
                        isInterstitialFadeReceived = true
                        initModeChange(requestedModeId)
                    }
                }
                INTERSTITIAL_TIMEOUT_MSG -> {
                    if (!isInterstitialFadeReceived) {
                        Log.w(TAG, "Didn't received any broadcast for interstitial text fade till time out, starting the mode change.")
                        isInterstitialFadeReceived = true //So we don't do another.
                        initModeChange(requestedModeId)
                    }
                }
            }
        }

        private fun maybeDoACallback(mode: Mode?) {
            if (callbackListener != null) {
                Log.d(TAG, "Sending callback to listener")
                callbackListener?.onModeChanged(mode)
            } else {
                Log.d(TAG, "Can't issue callback as no listener registered")
            }
        }

        /**
         * Removal of message and unregistering receiver after mode set is done.
         */
        fun doPostModeSetCleanup() {
            // FIX: or asked for, its state not told yet: the switch called off in its first 2 s (see cancelPendingSwitch), or its
            // broadcast not come, left Amazon's overlay on the screen
            if (currentOverlayStatus != OVERLAY_STATE_DISMISSED || isOverlayShown) {
                Log.i(TAG, "Tearing down the overlay Post mode switch attempt.")
                currentOverlayStatus = OVERLAY_STATE_DISMISSED
                hideOptimizingOverlay()
            }
            synchronized(isSetModeInProgress) {
                // need these to be run in order, tell compiler
                // not to reorder the instructions.
                removeMessages(MODE_CHANGE_TIMEOUT_MSG)
                removeMessages(INTERSTITIAL_TIMEOUT_MSG)
                removeMessages(INTERSTITIAL_FADED_BROADCAST_MSG)
                isInterstitialFadeReceived = true
                showInterstitial = false
                if (isReceiversRegistered) {
                    displayListener?.let { displayManager.unregisterDisplayListener(it) }
                    unregisterReceiverSilently(overlayStateChangeReceiver)
                    isReceiversRegistered = false
                }
                removeMessages(MODE_CHANGED_MSG)
                callbackListener = null
                isSetModeInProgress.set(false)
            }
        }

        /**
         * Simple unregister. If error occurs, then swallow it silently.
         * @param receiver receiver
         */
        private fun unregisterReceiverSilently(receiver: BroadcastReceiver) {
            try {
                context.unregisterReceiver(receiver)
            } catch (e: IllegalArgumentException) { // swallow 'Receiver not registered'
                e.printStackTrace()
            }
        }
    }

    /**
     * Private class for receiving the
     * [com.amazon.tv.notification.modeswitch_overlay.extra.STATE STATE] events.
     */
    private inner class OverlayStateChangeReceiver : BroadcastReceiver() {
        private val overlayFadeCompleteExtra = 3

        override fun onReceive(context: Context, intent: Intent) {
            currentOverlayStatus = intent.getIntExtra(MODESWITCH_OVERLAY_EXTRA_STATE, -1)
            if (currentOverlayStatus == overlayFadeCompleteExtra && !isInterstitialFadeReceived) {
                workHandler.removeMessages(INTERSTITIAL_TIMEOUT_MSG)
                workHandler.sendMessage(workHandler.obtainMessage(INTERSTITIAL_FADED_BROADCAST_MSG))
                Log.i(TAG, "Got the Interstitial text fade broadcast, Starting the mode change")
            }
        }
    }

    /**
     * Returns the current Display mode.
     *
     * @return [Mode]
     * that is currently set on the system or NULL if an error occurred.
     */
    open fun getCurrentMode(): Mode? {
        val currentDisplay = currentDisplay ?: return null

        try {
            // Display.Mode is API 23, below the app's lowest: no reflection needed
            return toMode(currentDisplay.mode)
        } catch (e: RuntimeException) { // e.g. IllegalStateException: Unable to locate mode
            Log.e(TAG, "error getting mode", e)
        }

        return null
    }

    private fun toMode(mode: Display.Mode): Mode =
        internalDisplay.getModeInstance(mode.modeId, mode.physicalWidth, mode.physicalHeight, mode.refreshRate)

    /**
     * Returns all the supported modes.
     *
     * @return An array of
     * [Mode] objects, empty if an error occurred.
     */
    open val supportedModes: Array<Mode>
        get() {
            val currentDisplay = currentDisplay ?: return emptyArray()

            try {
                val supportedModes = currentDisplay.supportedModes
                return Array(supportedModes.size) { i -> toMode(supportedModes[i]) }
            } catch (e: RuntimeException) {
                Log.e(TAG, "error getting modes", e)
            }

            return emptyArray()
        }

    /**
     * Returns current [Display] object.
     * Assumes that the 1st display is the actual display.
     *
     * @return [Display]
     */
    private val currentDisplay: Display?
        get() {
            // FIX: the default display, as the window's mode and the refresh rate asked for are of it (see getStandInRefreshRate): the
            // first one listed was taken
            val defaultDisplay = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            if (defaultDisplay != null) {
                return defaultDisplay
            }
            val displays = displayManager.displays
            if (displays.isEmpty()) {
                Log.e(TAG, "ERROR on device to get the display")
                return null
            }
            //assuming the 1st display is the actual display.
            return displays[0]
        }

    /**
     * The display switched (see getCurrentDisplay): yes if it isn't known
     */
    private fun isCurrentDisplay(displayId: Int): Boolean {
        val display = currentDisplay
        return display == null || display.displayId == displayId
    }

    /**
     * Change the display mode to the supplied mode.
     *
     * Note that you must register a [UhdHelperListener] using
     * [registerModeChangeListener] to receive the callback for success or failure.
     * Also, note that this method need to be called from Main UI thread.
     *
     * The method will not attempt a mode switch and fail immediately with callback if
     * 1) Device SDK is less than Android L
     * 2) Device is Android L but not Amazon AFT* devices.
     *
     * @param targetWindow        [Window] to use for setting the display
     *                            and call parameters
     * @param modeId              The desired mode to switch to. Must be a valid mode supported
     *                            by the platform.
     * @param allowOverlayDisplay Flag request to allow display overlay on applicable device.
     */
    open fun setPreferredDisplayModeId(targetWindow: Window, modeId: Int, allowOverlayDisplay: Boolean) {
        var allowOverlayDisplay = allowOverlayDisplay

        if (modeId == 0) { // mode is not set
            return
        }

        /*
         * The Android M preview adds a preferredDisplayModeId to
         * WindowManager.LayoutParams.preferredDisplayModeId API. A PreferredDisplayModeId can be
         * set in the LayoutParams of any Window.
         */
        val deviceName = Build.MODEL

        if (isSetModeInProgress.get()) {
            if (isSwitchPending(targetWindow, modeId)) {
                // The same switch asked for again: the one in progress calls back once the display reports it
                Log.i(TAG, "setPreferredDisplayModeId: mode id $modeId is already being switched to")
                return
            }

            // FIX: a mode asked for while another was being switched to (e.g. the next video started before the display reported
            // the last one's) was refused with an error, and the display stayed in the wrong mode for the new video. The window asks
            // for the new one instead, and the display goes to whichever it was asked for last.
            Log.i(TAG, "setPreferredDisplayModeId: switching to mode id $modeId instead of ${workHandler.requestedModeId}")
            cancelPendingSwitch()
        }

        // Drop any stale early-return callback queued by a previous request before installing the new listener
        workHandler.removeMessages(SEND_CALLBACK_WITH_SUPPLIED_RESULT)

        // Let the handler know what listener to use, we will
        // send null callback in case of an error.
        workHandler.setCallbackListener(listener)

        val supportedDevice = DisplaySyncHelper.supportsDisplayModeChange()

        //Some basic failure conditions that need handling
        if (!supportedDevice) {
            Log.i(TAG, "Attempt to set preferred Display mode on an unsupported device: $deviceName")
            //send and cleanup
            workHandler.sendMessage(workHandler.obtainMessage(SEND_CALLBACK_WITH_SUPPLIED_RESULT, 1, 1, null))
            return
        } else if (!DisplaySyncHelper.isAmazonFireTVDevice()) {
            //We cannot not show interstitial for Non-Amazon Fire TV devices
            allowOverlayDisplay = false
        }
        val currentMode = getCurrentMode()
        if (currentMode == null || currentMode.modeId == modeId) {
            Log.i(TAG, "Current mode id same as mode id requested or is Null. Aborting.")
            if (currentMode != null) {
                // The display is already in it: a mode left on the window from before mustn't take it elsewhere later
                updatePreferredDisplayModeId(targetWindow, modeId)
            }
            //send and cleanup receivers/callback listeners
            workHandler.sendMessage(workHandler.obtainMessage(SEND_CALLBACK_WITH_SUPPLIED_RESULT, 1, 1, currentMode))
            return
        }
        //Check if the modeId given is even supported by the system.
        val supportedModes = this.supportedModes
        var isRequestedModeSupported = false
        var isRequestedModeUhd = false
        var requestedMode: Mode? = null
        for (mode in supportedModes) {
            if (mode.modeId == modeId) {
                isRequestedModeUhd = mode.physicalHeight >= HEIGHT_UHD
                isRequestedModeSupported = true
                requestedMode = mode
                break
            }
        }
        if (!isRequestedModeSupported) {
            Log.e(TAG, "Requested mode id not among the supported Mode Id.")
            //send and cleanup receivers/callback listeners
            workHandler.sendMessage(workHandler.obtainMessage(SEND_CALLBACK_WITH_SUPPLIED_RESULT, 1, 1, null))
            return
        }

        //We are now going to do setMode call and will do callback for it.
        isSetModeInProgress.set(true)
        //Let the handler know what modeId onDisplayChanged callback event to look for
        workHandler.setExpectedMode(modeId, requestedMode)
        // FIX: exported: the broadcast is Amazon's system app's, another app's. Not exported, Android 13+ dropped it, and each UHD switch
        // waited out the overlay's 2 s (see INTERSTITIAL_TIMEOUT_MSG).
        ContextCompat.registerReceiver(
            context, overlayStateChangeReceiver, IntentFilter(MODESWITCH_OVERLAY_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED
        )
        displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}

            override fun onDisplayRemoved(displayId: Int) {}

            override fun onDisplayChanged(displayId: Int) {
                // FIX: the display switched only: another one's change (e.g. a virtual or presentation display) was taken for it, and
                // told as a mode reported that wasn't the one asked for
                if (!isCurrentDisplay(displayId)) {
                    return
                }

                val display = displayManager.getDisplay(displayId)
                if (display != null) {
                    Log.i(TAG, "onDisplayChanged. id= $displayId $display")
                }
                workHandler.obtainMessage(MODE_CHANGED_MSG).sendToTarget()
            }
        }
        displayListener?.let { displayManager.registerDisplayListener(it, workHandler) }
        isReceiversRegistered = true

        this.targetWindow = WeakReference(targetWindow)
        showInterstitial = allowOverlayDisplay && isRequestedModeUhd

        //Also check if flag is available, otherwise fail and return
        if (showInterstitial) {
            isInterstitialFadeReceived = false
            showOptimizingOverlay()
            workHandler.sendMessageDelayed(
                workHandler.obtainMessage(INTERSTITIAL_TIMEOUT_MSG), SHOW_INTERSTITIAL_TIMEOUT_DELAY_MS.toLong()
            )
        } else {
            initModeChange(modeId)
        }
    }

    /**
     * How long the switch asked for waits before the window asks for its mode, in ms: Amazon's overlay shown first (see
     * showInterstitial), 0 for none
     */
    fun getSwitchStartDelayMs(): Long =
        if (isSetModeInProgress.get() && showInterstitial && !isInterstitialFadeReceived) {
            SHOW_INTERSTITIAL_TIMEOUT_DELAY_MS.toLong()
        } else {
            0
        }

    /**
     * Whether the window is being switched to the mode: asked for, and the display hasn't reported it yet
     */
    open fun isSwitchPending(window: Window?, modeId: Int): Boolean =
        // FIX: on Fire TV the window asks for the mode only once Amazon's overlay is shown (see INTERSTITIAL_TIMEOUT_MSG): asked for again
        // meanwhile, the switch was started over, overlay and all
        isSetModeInProgress.get() && window != null && window === targetWindow.get() &&
            workHandler.requestedModeId == modeId &&
            (window.attributes.preferredDisplayModeId == modeId || (showInterstitial && !isInterstitialFadeReceived))

    /**
     * The window of the switch (see setPreferredDisplayModeId) is shown full screen: Android switches the display for it. Not after its
     * activity stopped (e.g. Home with background playback), nor in PIP.
     */
    open fun isTargetWindowShown(): Boolean = isWindowShown(targetWindow.get())

    /**
     * Stops waiting for the switch in progress, without a callback: nothing is told of it any more
     */
    open fun cancelPendingSwitch() {
        // Messages of the old switch (its timeout, a display change, or a queued early-return result) aren't for the next one
        workHandler.removeCallbacksAndMessages(null)
        workHandler.setCallbackListener(null)

        if (!isSetModeInProgress.get()) {
            return
        }

        workHandler.doPostModeSetCleanup()
    }

    /**
     * Whether the display goes from its current mode to the one without a blank screen: the same size, and a refresh rate Android
     * says it switches to seamlessly (Android 12+, e.g. HDMI QMS). Not known before Android 12: false.
     */
    fun isSeamlessSwitch(target: Mode?): Boolean {
        val test = seamlessSwitchTest
        return target != null && test.test(target)
    }

    /**
     * isSeamlessSwitch for many modes: the display's mode is read once
     */
    open val seamlessSwitchTest: Predicate<Mode>
        get() {
            if (Build.VERSION.SDK_INT < 31) {
                return Predicate { false }
            }

            val display = currentDisplay ?: return Predicate { false }

            return try {
                val current = display.mode
                Predicate { target -> target != null && isSeamlessSwitch(current, target) }
            } catch (e: RuntimeException) { // e.g. IllegalStateException: Unable to locate mode
                Log.e(TAG, "isSeamlessSwitch: error", e)
                Predicate { false }
            }
        }

    /**
     * A mode of the display has refresh rates Android says it switches to seamlessly (Android 12+), e.g. with HDMI QMS
     */
    fun hasSeamlessRates(): Boolean {
        if (Build.VERSION.SDK_INT < 31) {
            return false
        }

        val display = currentDisplay ?: return false

        try {
            for (mode in display.supportedModes) {
                val rates = mode.alternativeRefreshRates

                if (rates != null && rates.isNotEmpty()) {
                    return true
                }
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, "hasSeamlessRates: error", e)
        }

        return false
    }

    private fun initModeChange(modeId: Int) {
        val targetWindow = targetWindow.get()

        if (targetWindow == null) { // the player gone meanwhile
            workHandler.sendMessage(workHandler.obtainMessage(SEND_CALLBACK_WITH_SUPPLIED_RESULT, 1, 1, null))
            return
        }

        val windowAttributes = targetWindow.attributes

        try {
            // attempt mode switch. FIX: given to the window even if it asked for it already (e.g. a switch before that timed out, or
            // asked for while the player was hidden): the switch waited for its report with nothing asked, till its timeout.
            windowAttributes.preferredDisplayModeId = modeId
            setPreferredRefreshRate(targetWindow, windowAttributes)
            targetWindow.attributes = windowAttributes
        } catch (e: Exception) {
            Log.e(TAG, "error getting field", e)
            // send and cleanup receivers/callback listeners
            workHandler.sendMessage(workHandler.obtainMessage(SEND_CALLBACK_WITH_SUPPLIED_RESULT, 1, 1, null))
            return
        }
        // We assume that the mode change is not instantaneous and will send the onDisplayChanged callback.
        // Start the clock on the mode change timeout
        workHandler.sendMessageDelayed(
            workHandler.obtainMessage(MODE_CHANGE_TIMEOUT_MSG), SET_MODE_TIMEOUT_DELAY_MS.toLong()
        )
    }

    /**
     * Send the broadcast to show overlay display
     */
    private fun showOptimizingOverlay() {
        isOverlayShown = true
        val overlayIntent = Intent(MODESWITCH_OVERLAY_ENABLE)
        context.sendBroadcast(overlayIntent)
        Log.i(TAG, "Sending the broadcast to display overlay")
    }

    /**
     * Send the broadcast to hide overlay display if showing.
     */
    private fun hideOptimizingOverlay() {
        isOverlayShown = false
        val overlayIntent = Intent(MODESWITCH_OVERLAY_DISABLE)
        context.sendBroadcast(overlayIntent)
        Log.i(TAG, "Sending the broadcast to hide display overlay")
    }

    /**
     * Register a [UhdHelperListener] to be notified of result
     * of the [setPreferredDisplayModeId] call.
     *
     * @param listener that will receive the result of the callback.
     */
    fun registerModeChangeListener(listener: UhdHelperListener) {
        this.listener = listener
    }

    /**
     * Register the [UhdHelperListener]
     */
    fun unregisterDisplayModeChangeListener(listener: UhdHelperListener) {
        this.listener = null
    }

    companion object {
        @JvmField
        val version = "v1.1"

        @JvmField
        val MODESWITCH_OVERLAY_ENABLE = "com.amazon.tv.notification.modeswitch_overlay.action.ENABLE"

        @JvmField
        val MODESWITCH_OVERLAY_DISABLE = "com.amazon.tv.notification.modeswitch_overlay.action.DISABLE"

        @JvmField
        val MODESWITCH_OVERLAY_EXTRA_STATE = "com.amazon.tv.notification.modeswitch_overlay.extra.STATE"

        @JvmField
        val MODESWITCH_OVERLAY_STATE_CHANGED = "com.amazon.tv.notification.modeswitch_overlay.action.STATE_CHANGED"

        @JvmField
        val OVERLAY_STATE_DISMISSED = 0

        /**
         * Physical height of UHD in pixels
         */
        @JvmField
        val HEIGHT_UHD = 2160

        /**
         * ms to wait for broadcast before declaring timeout.
         */
        @JvmField
        val SET_MODE_TIMEOUT_DELAY_MS = 15 * 1000

        /**
         * ms to wait for Interstitial broadcast before declaring timeout.
         */
        @JvmField
        val SHOW_INTERSTITIAL_TIMEOUT_DELAY_MS = 2 * 1000

        /**
         * Refresh rates closer than this, in Hz, are the same (see [isSameRate])
         */
        @JvmField
        val RATE_TOLERANCE = 0.01f

        /**
         * The NTSC rates, 1000/1001 of the whole ones, as displays report them: calculated, e.g. 47.952 Hz for 48000/1001
         */
        @JvmField
        val NTSC_24 = 24_000f / 1_001f

        @JvmField
        val NTSC_25 = 25_000f / 1_001f

        @JvmField
        val NTSC_30 = 30_000f / 1_001f

        @JvmField
        val NTSC_48 = 48_000f / 1_001f

        @JvmField
        val NTSC_50 = 50_000f / 1_001f

        @JvmField
        val NTSC_60 = 60_000f / 1_001f

        private const val TAG = "UhdHelper"
        private const val MODE_CHANGED_MSG = 1
        private const val MODE_CHANGE_TIMEOUT_MSG = 2
        private const val SEND_CALLBACK_WITH_SUPPLIED_RESULT = 3
        private const val INTERSTITIAL_FADED_BROADCAST_MSG = 4
        private const val INTERSTITIAL_TIMEOUT_MSG = 5

        /**
         * Of the mode the display was in before the AFR switched it (see setDefaultModeSize), 0 if not known
         */
        @Volatile
        private var defaultModeWidth = 0

        @Volatile
        private var defaultModeHeight = 0

        /**
         * The window is shown full screen: Android switches the display for it. Not after its activity stopped, nor in PIP.
         */
        @JvmStatic
        fun isWindowShown(window: Window?): Boolean {
            if (window == null) {
                return false
            }

            val decorView = window.peekDecorView()

            return decorView != null && decorView.isShown
        }

        @JvmStatic
        fun isSameRate(rate: Float, other: Float): Boolean = abs(rate - other) < RATE_TOLERANCE

        /**
         * The refresh rate is one listed (in thousandths of Hz), as the display's modes have them: 47.952 Hz and 48 Hz apart
         */
        @JvmStatic
        fun isListedRate(refreshRate: Float, ratesMilli: List<Int>?): Boolean {
            if (ratesMilli == null) {
                return false
            }

            for (rateMilli in ratesMilli) {
                if (isSameRate(refreshRate, rateMilli / 1000f)) {
                    return true
                }
            }

            return false
        }

        /**
         * The window asks for the mode instead of another it was asking for. Doesn't make the window ask for a mode it wasn't asking
         * for one (0): the display stays the system's to choose.
         */
        @JvmStatic
        fun updatePreferredDisplayModeId(window: Window?, modeId: Int) {
            if (window == null || modeId == 0) {
                return
            }

            val params = window.attributes

            if (params.preferredDisplayModeId == 0 || params.preferredDisplayModeId == modeId) {
                return
            }

            Log.i(TAG, "Window asked for mode id ${params.preferredDisplayModeId}, now $modeId")
            params.preferredDisplayModeId = modeId
            setPreferredRefreshRate(window, params)
            window.attributes = params
        }

        /**
         * The window asks for the mode the display is in, whether or not it was asking for one: for a mode the video plays in that the
         * system made for it (see DisplaySyncHelper#syncDisplayMode), as for one asked for
         */
        @JvmStatic
        fun pinPreferredDisplayModeId(window: Window?, modeId: Int) {
            if (window == null || modeId == 0) {
                return
            }

            val params = window.attributes

            if (params.preferredDisplayModeId == modeId) {
                return
            }

            Log.i(TAG, "Window asked for mode id ${params.preferredDisplayModeId}, now $modeId (the one the display is in)")
            params.preferredDisplayModeId = modeId
            setPreferredRefreshRate(window, params)
            window.attributes = params
        }

        /**
         * Takes back the mode asked for the window (see setPreferredDisplayModeId): the display is the system's to choose again once
         * the window has been laid out
         *
         * @return true if the window asked for one
         */
        @JvmStatic
        fun clearPreferredDisplayModeId(window: Window?): Boolean {
            if (window == null) {
                return false
            }

            val params = window.attributes

            if (params.preferredDisplayModeId == 0) {
                return false
            }

            params.preferredDisplayModeId = 0
            setPreferredRefreshRate(window, params)
            window.attributes = params

            return true
        }

        /**
         * The window asks for the mode, 0 for none (the display the system's to choose), with the refresh rate that stands for it on
         * Android 14+ (see syncPreferredRefreshRate). For the app's windows other than the player's (see ModeSyncManager).
         *
         * @return true if the window was given other params: they're taken with its next layout
         */
        @JvmStatic
        fun setWindowMode(window: Window?, modeId: Int): Boolean {
            if (window == null || Build.VERSION.SDK_INT < 23) {
                return false
            }

            val params = window.attributes
            val changed = params.preferredDisplayModeId != modeId
            params.preferredDisplayModeId = modeId

            if (setPreferredRefreshRate(window, params) || changed) {
                window.attributes = params
                return true
            }

            return false
        }

        /**
         * The id the display lists the mode under now, by its size and rate: ids may be given again when the display's modes change
         * (e.g. the HDMI link made again). The same id first. 0 if the display doesn't list it.
         */
        @JvmStatic
        fun findListedModeId(context: Context?, mode: Mode?): Int {
            if (context == null || mode == null || Build.VERSION.SDK_INT < 23) {
                return 0
            }

            try {
                val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
                val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 0

                var sameModeId = 0

                for (listed in display.supportedModes) {
                    if (listed.physicalWidth != mode.physicalWidth || listed.physicalHeight != mode.physicalHeight ||
                        !isSameRate(listed.refreshRate, mode.refreshRate)
                    ) {
                        continue
                    }

                    if (listed.modeId == mode.modeId) {
                        return listed.modeId
                    }

                    if (sameModeId == 0) {
                        sameModeId = listed.modeId
                    }
                }

                return sameModeId
            } catch (e: RuntimeException) {
                Log.e(TAG, "findListedModeId: error", e)
                return 0
            }
        }

        /**
         * Android 14+ ignores the mode a window asks for while the window is in a transition, e.g. while a panel opened over the player
         * (comments, settings) closes: the display goes to the system's mode and back, blanking twice. The window's refresh rate is still
         * honoured then, so it's asked for too: the display stays at the video's rate. See SmartTube issue 4449.
         *
         * Only for a mode of the display's default size, and not in PIP. A refresh rate on its own stands for the mode of that rate in the
         * default size: for another size it would switch the resolution during the transition instead, and in PIP it would hold the
         * whole screen at the video's rate.
         *
         * Before Android 14, nothing: the window's refresh rate is left as it was.
         */
        @JvmStatic
        fun syncPreferredRefreshRate(window: Window?) {
            if (window == null || Build.VERSION.SDK_INT < 34) {
                return
            }

            val params = window.attributes

            if (setPreferredRefreshRate(window, params)) {
                window.attributes = params
            }
        }

        /**
         * The mode the display is in before the AFR switches it (see DisplaySyncHelper#saveOriginalState): the system's default one, whose
         * size Android gives a refresh rate asked for on its own (see syncPreferredRefreshRate). The UI may be drawn at another size, e.g.
         * 1080p on a display in 4K.
         */
        @JvmStatic
        fun setDefaultModeSize(mode: Mode?) {
            if (mode != null) {
                defaultModeWidth = mode.physicalWidth
                defaultModeHeight = mode.physicalHeight
            }
        }

        /**
         * Forgets the size of the default mode (see setDefaultModeSize): for tests, with what was read of the display (see
         * AutoFrameRateHelper#resetInstance)
         */
        @VisibleForTesting
        @JvmStatic
        fun resetDefaultModeSize() {
            defaultModeWidth = 0
            defaultModeHeight = 0
        }

        /**
         * See syncPreferredRefreshRate. Sets the params only, true if they changed: they're for the window to be given.
         */
        private fun setPreferredRefreshRate(window: Window, params: WindowManager.LayoutParams): Boolean {
            if (Build.VERSION.SDK_INT < 34) {
                return false
            }

            val refreshRate = getStandInRefreshRate(window, params.preferredDisplayModeId)

            if (java.lang.Float.compare(params.preferredRefreshRate, refreshRate) == 0) {
                return false
            }

            Log.i(TAG, "Window refresh rate ${params.preferredRefreshRate}, now $refreshRate")
            params.preferredRefreshRate = refreshRate

            return true
        }

        /**
         * The refresh rate that stands for the mode while Android ignores the mode (see syncPreferredRefreshRate), 0 for none
         */
        private fun getStandInRefreshRate(window: Window, modeId: Int): Float {
            if (modeId == 0) {
                return 0f
            }

            val context = window.context

            try {
                val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
                val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 0f

                val size = Point(defaultModeWidth, defaultModeHeight)

                if (size.x <= 0 || size.y <= 0) {
                    // Not known: the size the UI is drawn at, the default one's on most devices
                    display.getRealSize(size)
                }

                for (mode in display.supportedModes) {
                    if (mode.modeId == modeId) {
                        return if (mode.physicalWidth == size.x && mode.physicalHeight == size.y) mode.refreshRate else 0f
                    }
                }
            } catch (e: RuntimeException) { // e.g. a display gone
                Log.e(TAG, "getStandInRefreshRate: error", e)
            }

            return 0f
        }

        private fun isSeamlessSwitch(current: Display.Mode?, target: Mode): Boolean {
            if (current == null) {
                return false
            }

            if (current.modeId == target.modeId) {
                return true // nothing to switch
            }

            // Another mode of the same size and rate (listed twice, e.g. in another group) isn't among the alternative rates: not known
            if (current.physicalWidth != target.physicalWidth || current.physicalHeight != target.physicalHeight) {
                return false
            }

            val alternativeRates = current.alternativeRefreshRates ?: return false

            for (rate in alternativeRates) {
                if (isSameRate(rate, target.refreshRate)) {
                    return true
                }
            }

            return false
        }

        /**
         * The same size and refresh rate, whatever the id the display gives it
         */
        @JvmStatic
        fun isSameMode(mode: Mode?, other: Mode?): Boolean =
            mode != null && other != null && mode.physicalWidth == other.physicalWidth &&
                mode.physicalHeight == other.physicalHeight && isSameRate(mode.refreshRate, other.refreshRate)

        /**
         * For the debug overlay, short: e.g. "3840x2160@59.94", "1920x1080@24"
         */
        @JvmStatic
        fun toShortResolution(mode: Mode?): String? {
            if (mode == null) {
                return null
            }

            return mode.physicalWidth.toString() + "x" + mode.physicalHeight + "@" + formatRate(mode.refreshRate)
        }

        /**
         * A rate without trailing zeros, to the thousandth: e.g. "24", "59.94", "23.976"
         */
        @JvmStatic
        fun formatRate(rate: Float): String {
            val result = String.format(Locale.US, "%.3f", rate)
            val point = result.indexOf('.')

            if (point == -1) {
                return result
            }

            var end = result.length

            while (end > point + 1 && result[end - 1] == '0') {
                end--
            }

            return result.substring(0, if (end == point + 1) point else end)
        }

        @JvmStatic
        fun toResolution(mode: Mode?): String? {
            if (mode == null) {
                return null
            }

            return String.format("%sx%s@%s", mode.physicalWidth, mode.physicalHeight, mode.refreshRate)
        }

        @JvmStatic
        fun getCurrentMode(context: Context): Mode? {
            if (Build.VERSION.SDK_INT < 23) {
                // the results will be higher than using the activity context object or the getWindowManager() shortcut
                val wm = context.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val display = wm.defaultDisplay

                if (display == null) {
                    return null
                }

                val size = Point()
                display.getSize(size)

                return Mode(0, size.x, size.y, display.refreshRate)
            } else {
                val display = getCurrentDisplay(context) ?: return null
                val mode = display.mode

                return Mode(mode.modeId, mode.physicalWidth, mode.physicalHeight, mode.refreshRate)
            }
        }

        private fun getCurrentDisplay(context: Context): Display? {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
                ?: return null
            val displays = displayManager.displays
            if (displays.isEmpty()) {
                return null
            }
            //assuming the 1st display is the actual display.
            return displays[0]
        }
    }
}
