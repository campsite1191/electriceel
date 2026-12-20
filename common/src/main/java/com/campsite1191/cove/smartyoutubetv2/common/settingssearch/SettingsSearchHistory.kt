package com.campsite1191.cove.smartyoutubetv2.common.settingssearch

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs
import java.util.Locale

/**
 * The texts searched in the settings, the latest first, as the search history of the videos: each account has its own. A text is
 * kept once, at the place of its latest search (case doesn't matter), and the oldest go past [MAX_SIZE].
 */
class SettingsSearchHistory private constructor(context: Context) {
    private val mAppPrefs: AppPrefs = AppPrefs.instance(context)

    /**
     * @return the latest first
     */
    fun get(): List<String> {
        val texts = Helpers.splitArray(mAppPrefs.getProfileData(SETTINGS_SEARCH_HISTORY))

        return if (texts != null) ArrayList(texts.toList()) else ArrayList()
    }

    fun add(text: String?) {
        val searched = if (text != null) text.replace(DELIM, " ").trim() else ""

        if (searched.isEmpty()) {
            return
        }

        val history = get().toMutableList()
        val key = searched.lowercase(Locale.ROOT)

        for (i in history.indices.reversed()) {
            if (history[i].lowercase(Locale.ROOT) == key) {
                history.removeAt(i)
            }
        }

        history.add(0, searched)

        while (history.size > MAX_SIZE) {
            history.removeAt(history.size - 1)
        }

        mAppPrefs.setProfileData(SETTINGS_SEARCH_HISTORY, Helpers.mergeList(history))
    }

    fun clear() {
        mAppPrefs.setProfileData(SETTINGS_SEARCH_HISTORY, "")
    }

    companion object {
        private const val SETTINGS_SEARCH_HISTORY = "settings_search_history"
        private const val MAX_SIZE = 10

        /**
         * Between the texts kept (see Helpers.mergeList): a text can't have it
         */
        private const val DELIM = "%AR%"

        @JvmStatic
        fun instance(context: Context): SettingsSearchHistory = SettingsSearchHistory(context.applicationContext)
    }
}
