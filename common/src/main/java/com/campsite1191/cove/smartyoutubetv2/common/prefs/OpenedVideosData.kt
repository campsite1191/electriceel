package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Hides every video with progress on it, however little, from the feeds (see VideoGroup). Off by default.<br></br>
 * Each account has its own values.
 */
class OpenedVideosData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isHidden: Boolean
        get() = getBoolean(HIDDEN_INDEX)
        set(hide) = setBoolean(HIDDEN_INDEX, hide)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val HIDDEN_INDEX = 0

        private var instance: OpenedVideosData? = null

        @JvmStatic
        fun instance(context: Context?): OpenedVideosData =
            instance ?: OpenedVideosData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
