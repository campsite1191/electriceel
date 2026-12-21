package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Shows the end screen the creator put over the last seconds of a video (see EndScreenController). Off by default.<br></br>
 * Each account has its own value.
 */
class EndScreenData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isShowEnabled: Boolean
        get() = getBoolean(SHOW_INDEX, false)
        set(enable) = setBoolean(SHOW_INDEX, enable)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val SHOW_INDEX = 0

        private var instance: EndScreenData? = null

        @JvmStatic
        fun instance(context: Context?): EndScreenData =
            instance ?: EndScreenData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
