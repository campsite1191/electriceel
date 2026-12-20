package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.DisplaySyncHelper
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal.UhdHelper

import java.util.Locale

/**
 * What the auto frame rate (AFR) does for the video playing, for the debug overlay (see PlayerDiagnostics): the way the display is to
 * follow the video's frame rate (the backend, see AutoFrameRateController#describeBackend) and what the app's own mode switching last
 * did. Whether the display then follows it is told from the display's refresh rate against the frame rate (see #describeMatch). Main
 * thread.
 */
class AfrStatus private constructor() {
    companion object {
        /**
         * The mode switching's (see DisplaySyncHelper#MATCH_TOLERANCE): the overlay says a match where it switches for one
         */
        @VisibleForTesting
        @JvmField
        internal val MATCH_TOLERANCE = DisplaySyncHelper.MATCH_TOLERANCE

        private var sBackend: String? = null
        private var sModeSwitch: String? = null

        /**
         * @param backend e.g. "App: display mode", null when no video plays
         */
        @JvmStatic
        fun onBackend(backend: String?) {
            sBackend = backend
        }

        /**
         * What the app's own mode switching last did for the video, e.g. "Switching to 3840x2160@47.952 (not seamless)". Null when it isn't
         * the app that switches.
         */
        @JvmStatic
        fun onModeSwitch(modeSwitch: String?) {
            sModeSwitch = modeSwitch
        }

        @JvmStatic
        fun getBackend(): String? {
            return sBackend
        }

        @JvmStatic
        fun getModeSwitch(): String? {
            return sModeSwitch
        }

        /**
         * Whether the display follows the video: its refresh rate a whole multiple of the frame rate the video plays at (e.g. "Engaged:
         * 23.976 fps on 47.952 Hz (2x)", "Not engaged: 23.976 fps on 24 Hz (slip every 42 s)"), whatever made it so (the app, the system, the user, or the display was already at it). Null when
         * either isn't known.
         */
        @JvmStatic
        fun describeMatch(frameRate: Float, refreshRate: Float): String? {
            if (!(frameRate > 0) || !(refreshRate > 0) || frameRate.isInfinite() || refreshRate.isInfinite()) {
                return null
            }

            // Short, for the overlay's width: e.g. "23.976 fps on 24 Hz"
            val rates = UhdHelper.formatRate(frameRate) + " fps on " + UhdHelper.formatRate(refreshRate) + " Hz"
            val multiple = Math.round(refreshRate / frameRate)

            if (multiple >= 1 && DisplaySyncHelper.getCadenceError(refreshRate, frameRate) < MATCH_TOLERANCE) {
                return String.format(Locale.US, "Engaged: %s (%dx)", rates, multiple)
            }

            // Each frame shown for the same time on average, but one held a refresh more or less now and then: how often. FIX: in refreshes,
            // not frames: 23.976 fps on 48 Hz slips every 21 s (a refresh over 500 frames), not 42 (a frame, two refreshes).
            val slipPerSecond = if (multiple >= 1) Math.abs(refreshRate - multiple * frameRate) else frameRate
            val slipEverySeconds = 1f / slipPerSecond

            if (multiple >= 1 && slipEverySeconds >= 1) {
                return String.format(Locale.US, "Not engaged: %s (slip every %.0f s)", rates, slipEverySeconds)
            }

            return String.format(Locale.US, "Not engaged: %s (judder)", rates)
        }

        /**
         * The frame rate the AFR plays the video at, and what it's from (see AutoFrameRateHelper#getPlayFrameRate): e.g. "59.94 fps (timed)",
         * "60 fps (YouTube)", "59.94 fps (YouTube 60, Fix fps)". Null when not known.
         *
         * @param frameRate the format's
         * @param measuredFrameRate timed from the video's frames (see FrameRateMeter), 0 or less if not
         */
        @JvmStatic
        fun describeFrameRate(frameRate: Float, measuredFrameRate: Float, isFpsCorrectionEnabled: Boolean): String? {
            if (!(frameRate > 0)) {
                return null
            }

            val playFrameRate = AutoFrameRateHelper.getPlayFrameRate(frameRate, measuredFrameRate, isFpsCorrectionEnabled)
            val rate = UhdHelper.formatRate(playFrameRate) + " fps"

            if (measuredFrameRate > 0 && playFrameRate == measuredFrameRate) {
                return "$rate (timed)"
            }

            if (playFrameRate != AutoFrameRateHelper.toExactFrameRate(frameRate)) {
                return "$rate (YouTube " + UhdHelper.formatRate(frameRate) + ", Fix fps)"
            }

            return "$rate (YouTube)"
        }

        /**
         * Whether the player's window keeps the video's refresh rate while a panel over it closes (Android 14+, see
         * UhdHelper#syncPreferredRefreshRate)
         *
         * @param modeId the display mode the window asks for, 0 for none
         * @param refreshRate the refresh rate the window asks for, 0 for none
         */
        @JvmStatic
        fun describePanelRefreshRate(modeId: Int, refreshRate: Float): String {
            if (modeId == 0) {
                return "Not needed"
            }

            if (refreshRate > 0) {
                return "Kept at " + UhdHelper.formatRate(refreshRate) + " Hz"
            }

            // e.g. a 4K mode on a display whose default is 1080p: a rate alone would be the default's size
            return "Not kept: not the default size"
        }

        /**
         * What the video surface last told the display with Surface#setFrameRate (see MediaCodecVideoRenderer#getSurfaceFrameRate), on
         * Android 12+ (the app tells nothing before)
         */
        @JvmStatic
        fun describeSurfaceFrameRate(frameRate: Float, strategy: Int, failed: Boolean): String {
            if (!(frameRate > 0)) {
                return if (failed) "None (Android refused the call)" else "None"
            }

            val result = String.format(Locale.US, "%.3f fps", frameRate) +
                (if (strategy == VideoFrameRateHint.CHANGE_FRAME_RATE_ALWAYS) ", always" else ", only if seamless")

            return if (failed) "$result (Android refused the call)" else result
        }

        /**
         * The backend's part for the surface's frame rate (see AutoFrameRateController#describeBackend)
         */
        const val SURFACE_FRAME_RATE_BACKEND = " + Surface.setFrameRate"

        /**
         * The backend as the debug overlay shows it. FIX: without the surface's frame rate where it can't switch the display (see
         * isSurfaceFrameRateUsable): "+ Surface.setFrameRate" was told over its row's "Not used".
         */
        @JvmStatic
        fun describeBackend(backend: String?, isSurfaceFrameRateUsable: Boolean): String? {
            return if (backend != null && !isSurfaceFrameRateUsable) backend.replace(SURFACE_FRAME_RATE_BACKEND, "") else backend
        }

        /**
         * The surface frame rate can switch the display (see AutoFrameRateController#getFrameRateHint): the app asks for a seamless
         * switch only, so not on a display without seamless rates, nor with the user's "Match content frame rate" Never, which Android
         * ignores it for. "Not used" otherwise.
         *
         * @param preference the user's "Match content frame rate" (see describeMatchContentPreference), -1 if not known
         * @param hasSeamlessRates a mode of the display has refresh rates it switches to seamlessly (Display.Mode#getAlternativeRefreshRates)
         */
        @JvmStatic
        fun isSurfaceFrameRateUsable(preference: Int, hasSeamlessRates: Boolean): Boolean {
            return preference != 0 && hasSeamlessRates // 0: MATCH_CONTENT_FRAMERATE_NEVER
        }

        /**
         * The user's "Match content frame rate" (Android 12+, see DisplayManager#getMatchContentFrameRateUserPreference) as Android TV's
         * settings word it
         */
        @JvmStatic
        fun describeMatchContentPreference(preference: Int): String {
            return when (preference) {
                0 -> "Never" // MATCH_CONTENT_FRAMERATE_NEVER
                1 -> "Seamless only" // MATCH_CONTENT_FRAMERATE_SEAMLESSS_ONLY
                2 -> "Always" // MATCH_CONTENT_FRAMERATE_ALWAYS
                else -> "Unknown"
            }
        }
    }
}
