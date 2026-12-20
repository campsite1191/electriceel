package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Subtitles one sentence at a time (see SentenceSubtitles). Off by default.<br></br>
 * Each account has its own value.
 */
class SentenceSubtitlesData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    fun isEnabled(): Boolean = getBoolean(ENABLED_INDEX)

    fun setEnabled(enable: Boolean) {
        setBoolean(ENABLED_INDEX, enable)
    }

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val ENABLED_INDEX = 0

        private var instance: SentenceSubtitlesData? = null

        @JvmStatic
        fun instance(context: Context?): SentenceSubtitlesData =
            instance ?: SentenceSubtitlesData(checkNotNull(context)).also { instance = it }
    }
}
