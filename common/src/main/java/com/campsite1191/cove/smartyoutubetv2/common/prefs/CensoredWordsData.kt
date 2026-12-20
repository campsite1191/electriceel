package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Mutes the words YouTube's automatic captions censor (see CensoredWordsController). Off by default.<br></br>
 * Each account has its own value.
 */
class CensoredWordsData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isMuteEnabled: Boolean
        get() = getBoolean(MUTE_INDEX)
        set(enable) = setBoolean(MUTE_INDEX, enable)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val MUTE_INDEX = 0

        private var instance: CensoredWordsData? = null

        @JvmStatic
        fun instance(context: Context?): CensoredWordsData =
            instance ?: CensoredWordsData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
