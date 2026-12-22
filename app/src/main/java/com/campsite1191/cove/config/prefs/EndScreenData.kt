package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows the end screen the creator put over the last seconds of a video (see EndScreenController). Off by default.<br></br>
 * Each account has its own value.
 */
@Singleton
class EndScreenData @Inject constructor(@ApplicationContext context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isShowEnabled: Boolean
        get() = getBoolean(SHOW_INDEX, false)
        set(enable) = setBoolean(SHOW_INDEX, enable)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val SHOW_INDEX = 0
    }
}
