package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Each account has its own
 */
@Singleton
class DeArrowData @Inject constructor(@ApplicationContext context: Context) :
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
}
