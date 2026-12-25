package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Each account has its own
 */
@Singleton
class SearchData @Inject constructor(
    @ApplicationContext appContext: Context,
    private val appPrefs: AppPrefs
) : ProfileChangeListener {
    private var isRestoring = false

    var isInstantVoiceSearchEnabled: Boolean = false
    var searchOptions: Int = 0
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isFocusOnResultsEnabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isKeyboardAutoShowEnabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isTempBackgroundModeEnabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var tempBackgroundModeClass: Class<*>? = null

    var isTrendingSearchesEnabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isSearchHistoryDisabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isPopularSearchesDisabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isKeyboardFixEnabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    var isTypingCorrectionDisabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

    init {
        restoreData()
        appPrefs.addListener(this)
    }

    /**
     * The account (or the per account switch) has changed, the values are the new account's
     */
    override fun onProfileChanged() {
        restoreData()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(SEARCH_DATA)) {
            onProfileChanged()
        }
    }

    private fun restoreData() {
        val data = appPrefs.getProfileData(SEARCH_DATA)

        val split = Helpers.splitData(data)

        isRestoring = true
        try {
            // Off by default: Search opens with the text field focused; enabling it starts voice on open.
            // WARN: serious bug on Nvidia Shield with Instant Voice Search (can't type with the soft keyboard).
            isInstantVoiceSearchEnabled = Helpers.parseBoolean(split, 0, false)
            searchOptions = Helpers.parseInt(split, 1, 0)
            isFocusOnResultsEnabled = Helpers.parseBoolean(split, 2, true)
            isKeyboardAutoShowEnabled = Helpers.parseBoolean(split, 3, true)
            isTempBackgroundModeEnabled = Helpers.parseBoolean(split, 4, false)
            // mIsAltSpeechRecognizerEnabled
            isTrendingSearchesEnabled = Helpers.parseBoolean(split, 7, true)
            isSearchHistoryDisabled = Helpers.parseBoolean(split, 8, false)
            isPopularSearchesDisabled = Helpers.parseBoolean(split, 9, false)
            isKeyboardFixEnabled = Helpers.parseBoolean(split, 10, false)
            isTypingCorrectionDisabled = Helpers.parseBoolean(split, 11, true)
        } finally {
            isRestoring = false
        }
    }

    private fun persistUnlessRestoring() {
        if (!isRestoring) {
            persistData()
        }
    }

    private fun persistData() {
        appPrefs.setProfileData(
            SEARCH_DATA,
            Helpers.mergeData(
                isInstantVoiceSearchEnabled, searchOptions, isFocusOnResultsEnabled,
                isKeyboardAutoShowEnabled, isTempBackgroundModeEnabled, null, null,
                isTrendingSearchesEnabled, isSearchHistoryDisabled, isPopularSearchesDisabled,
                isKeyboardFixEnabled, isTypingCorrectionDisabled
            )
        )
    }

    companion object {

        val SEARCH_DATA = "search_data"
    }
}
