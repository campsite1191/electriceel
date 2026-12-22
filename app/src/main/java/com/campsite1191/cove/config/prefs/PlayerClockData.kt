package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The top right corner clocks of the player (the clock and the ending time, see PlayerData.isGlobalClockEnabled): whether they show
 * and hide with the controls. Off by default: always on the screen. Each video starts with it, the clocks button turns it on or off
 * for that video (see PlayerUIController).<br></br>
 * Each account has its own value. Kept apart from [PlayerData.VIDEO_PLAYER_DATA]: SmartTube adds its values at the end of that one.
 */
@Singleton
class PlayerClockData @Inject constructor(@ApplicationContext context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isAutoHideEnabled: Boolean
        get() = getBoolean(AUTO_HIDE_INDEX, false)
        set(enable) = setBoolean(AUTO_HIDE_INDEX, enable)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        @JvmField
        val AUTO_HIDE_INDEX = 0
    }
}
