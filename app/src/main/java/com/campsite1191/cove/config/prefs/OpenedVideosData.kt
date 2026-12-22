package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hides every video with progress on it, however little, from the feeds (see VideoGroup). Off by default.<br></br>
 * Each account has its own values.
 */
@Singleton
class OpenedVideosData @Inject constructor(@ApplicationContext context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isHidden: Boolean
        get() = getBoolean(HIDDEN_INDEX)
        set(hide) = setBoolean(HIDDEN_INDEX, hide)

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val HIDDEN_INDEX = 0
    }
}
