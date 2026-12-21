package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Each account has its own
 */
class DeArrowData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isDeArrowEnabled: Boolean
        get() = getBoolean(0)
        set(enable) = setBoolean(0, enable)

    var isReplaceTitlesEnabled: Boolean
        get() = getBoolean(1, true)
        set(enable) = setBoolean(1, enable)

    var isReplaceThumbnailsEnabled: Boolean
        get() = getBoolean(2, true)
        set(replace) = setBoolean(2, replace)

    companion object {
        private var instance: DeArrowData? = null

        @JvmStatic
        fun instance(context: Context?): DeArrowData =
            instance ?: DeArrowData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
