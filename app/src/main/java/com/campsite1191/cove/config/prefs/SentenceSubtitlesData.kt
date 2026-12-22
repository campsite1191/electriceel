package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Subtitles one sentence at a time (see SentenceSubtitles). Off by default.<br></br>
 * Each account has its own value.
 */
@Singleton
class SentenceSubtitlesData @Inject constructor(@ApplicationContext context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    fun isEnabled(): Boolean = getBoolean(ENABLED_INDEX)

    fun setEnabled(enable: Boolean) {
        setBoolean(ENABLED_INDEX, enable)
    }

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val ENABLED_INDEX = 0
    }
}
