package com.campsite1191.cove.config.prefs

import android.content.Context
import android.text.TextUtils
import com.campsite1191.cove.config.prefs.common.DataSaverBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The language of the second subtitles, shown under the first (see SecondSubtitlesController). Off by default.<br></br>
 * Each account has its own value.
 */
@Singleton
class SecondSubtitlesData @Inject constructor(@ApplicationContext context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    /**
     * YouTube's code of the language, e.g. "de" or "zh-Hans", null when off
     */
    val language: String?
        get() {
            val language = getString(LANGUAGE_INDEX, null)
            return if (TextUtils.isEmpty(language)) null else language
        }

    /**
     * The language's name as YouTube listed it, e.g. "German": shown for it on a video that doesn't have it. Null when off.
     */
    val name: String?
        get() = if (language != null) getString(NAME_INDEX, null) else null

    /**
     * @param language null for off
     */
    fun setLanguage(language: String?, name: String?) {
        // The language first: each set tells the listeners (see SecondSubtitlesController#onDataChange)
        setString(LANGUAGE_INDEX, language ?: "")
        setString(NAME_INDEX, if (language != null && name != null) name else "")
    }

    companion object {
        // Storage layout. Don't change: the values are saved by index.
        private const val LANGUAGE_INDEX = 0
        private const val NAME_INDEX = 1
    }
}
