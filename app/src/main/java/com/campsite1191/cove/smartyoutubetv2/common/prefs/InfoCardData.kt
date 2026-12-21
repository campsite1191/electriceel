package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Shows the cards a creator puts partway through a video (see InfoCardController). On by default.<br></br>
 * Each account has its own value.
 */
class InfoCardData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isShowEnabled: Boolean
        get() = getBoolean(SHOW_INDEX, true)
        set(enable) = setBoolean(SHOW_INDEX, enable)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val SHOW_INDEX = 0

        private var instance: InfoCardData? = null

        @JvmStatic
        fun instance(context: Context?): InfoCardData =
            instance ?: InfoCardData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
