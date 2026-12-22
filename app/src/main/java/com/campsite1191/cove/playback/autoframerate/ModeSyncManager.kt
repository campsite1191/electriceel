package com.campsite1191.cove.playback.autoframerate

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import android.app.Activity
import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.playback.autoframerate.internal.UhdHelper
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.lang.ref.WeakReference

class ModeSyncManager private constructor() {
    /**
     * The app's screens other than the player (see register)
     */
    private val activities = ArrayList<WeakReference<Activity>>()

    /**
     * The video's mode the app's other screens ask for after the player, as the user chose (see PlayerData#isAfrKeepModeEnabled)
     */
    private var keptMode: Mode? = null

    /**
     * FIX: a new player's window asks for the kept mode till the AFR asks for the video's (see AutoFrameRateController#applyAfr): it
     * covers the other screens, and asking for none it took the display back to the default mode first, a switch more each video
     */
    fun startPlayer(player: Activity?) {
        val mode = keptMode ?: return

        if (player == null || player.getWindow().getAttributes().preferredDisplayModeId != 0) {
            return
        }

        applyMode(player, mode)
    }

    /**
     * A screen of the app other than the player's: it asks for the kept mode, if any (see keepMode). Not the player's: its mode is the
     * AFR's own.
     */
    fun register(activity: Activity?) {
        if (activity == null) {
            return
        }

        removeActivity(activity)
        activities.add(WeakReference(activity))

        keptMode?.let { applyMode(activity, it) }
    }

    fun unregister(activity: Activity?) {
        removeActivity(activity)
    }

    /**
     * The app's other screens ask for the mode too: the display stays in it after the player, with no switch back and no black screen.
     * Based on afr-keep-mode by Dewi Jones.
     */
    fun keepMode(mode: Mode?) {
        if (mode == null) {
            clearKeptMode()
            return
        }

        keptMode = mode
        applyToAll(mode)
    }

    /**
     * The app's other screens ask for no mode again: the display's own
     */
    fun clearKeptMode() {
        if (keptMode == null) {
            return
        }

        keptMode = null
        applyToAll(null)
        // FIX: the display goes back from the kept mode now (e.g. the option turned off in the settings, or another account's): a player
        // opened meanwhile saved the kept mode as the original, the guard on it timed from the player left, maybe long ago (see
        // DisplaySyncHelper#saveOriginalState)
        // A kept mode means the app is initialized: the helper is reached from its context
        GlobalPreferencesEntryPoint.context()?.let { AutoFrameRateHelperEntryPoint.from(it).onDisplayGoingBack() }
    }

    /**
     * Lets go of the kept mode if it's below the lowest rate kept, or of a refresh rate the user skips (see isKeptRate)
     */
    fun clearKeptModeIfNotKept(minRateHz: Int, skippedRatesMilli: List<Int>?) {
        val mode = keptMode

        if (mode != null && !isKeptRate(mode.refreshRate, minRateHz, skippedRatesMilli)) {
            clearKeptMode()
        }
    }

    fun isKeepingMode(): Boolean = keptMode != null

    fun getKeptMode(): Mode? = keptMode

    private fun applyToAll(mode: Mode?) {
        for (activity in getActivities()) {
            applyMode(activity, mode)
        }
    }

    private fun applyMode(activity: Activity, mode: Mode?) {
        // The mode's id now: ids may be given again (e.g. the HDMI link made again). Not listed any more: none.
        val modeId = if (mode != null) UhdHelper.findListedModeId(activity, mode) else 0
        UhdHelper.setWindowMode(activity.getWindow(), modeId)
    }

    private fun getActivities(): List<Activity> {
        val result = ArrayList<Activity>()
        val iterator = activities.iterator()

        while (iterator.hasNext()) {
            val activity = iterator.next().get()

            if (activity == null || activity.isDestroyed) {
                iterator.remove()
            } else {
                result.add(activity)
            }
        }

        return result
    }

    private fun removeActivity(activity: Activity?) {
        val iterator = activities.iterator()

        while (iterator.hasNext()) {
            val item = iterator.next().get()

            if (item == null || item === activity) {
                iterator.remove()
            }
        }
    }

    companion object {
        private var instance: ModeSyncManager? = null

        @JvmStatic
        fun instance(): ModeSyncManager =
            instance ?: ModeSyncManager().also { instance = it }

        /**
         * The refresh rate is the lowest kept or above (see PlayerData#getAfrKeepModeMinRate): the NTSC rate of a minimum counts as it
         * (e.g. 59.94 Hz for 60 Hz, 47.952 Hz for 48 Hz). Kept at any rate with no minimum.
         *
         * @param minRateHz 0 for any
         */
        @JvmStatic
        fun isKeptRate(refreshRate: Float, minRateHz: Int): Boolean =
            minRateHz <= 0 || refreshRate >= minRateHz * 1000f / 1001f - UhdHelper.RATE_TOLERANCE

        /**
         * The refresh rate is kept (see isKeptRate), and isn't one the user skips (see PlayerData#getAfrSkipRefreshRates): a mode at it
         * isn't kept, as the display isn't switched to it for a video either
         *
         * @param skippedRatesMilli in thousandths of Hz
         */
        @JvmStatic
        fun isKeptRate(refreshRate: Float, minRateHz: Int, skippedRatesMilli: List<Int>?): Boolean =
            isKeptRate(refreshRate, minRateHz) && !UhdHelper.isListedRate(refreshRate, skippedRatesMilli)
    }
}
