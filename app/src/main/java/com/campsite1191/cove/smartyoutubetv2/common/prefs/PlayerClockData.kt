package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * The top right corner clocks of the player (the clock and the ending time, see PlayerData.isGlobalClockEnabled): whether they show
 * and hide with the controls. Off by default: always on the screen. Each video starts with it, the clocks button turns it on or off
 * for that video (see PlayerUIController).<br></br>
 * Each account has its own value. Kept apart from [PlayerData.VIDEO_PLAYER_DATA]: SmartTube adds its values at the end of that one.
 */
class PlayerClockData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isAutoHideEnabled: Boolean
        get() = getBoolean(AUTO_HIDE_INDEX, false)
        set(enable) = setBoolean(AUTO_HIDE_INDEX, enable)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        @JvmField
        val AUTO_HIDE_INDEX = 0

        private var instance: PlayerClockData? = null

        @JvmStatic
        fun instance(context: Context?): PlayerClockData =
            instance ?: PlayerClockData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
