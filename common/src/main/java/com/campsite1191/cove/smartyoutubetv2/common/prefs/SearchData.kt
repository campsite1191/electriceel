package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener

/**
 * Each account has its own
 */
class SearchData private constructor(appContext: Context) : ProfileChangeListener {
    private val appPrefs: AppPrefs = AppPrefs.instance(appContext)
    private var isRestoring = false

    var isInstantVoiceSearchEnabled: Boolean = false
        set(value) {
            field = value
            persistUnlessRestoring()
        }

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

    var speechRecognizerType: Int = 0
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
            // WARN: Don't enable Instant Voice Search
            // Serious bug on Nvidia Shield. Can't type anything with soft keyboard.
            // Other devices probably affected too.
            isInstantVoiceSearchEnabled = Helpers.parseBoolean(split, 0, true)
            searchOptions = Helpers.parseInt(split, 1, 0)
            isFocusOnResultsEnabled = Helpers.parseBoolean(split, 2, true)
            isKeyboardAutoShowEnabled = Helpers.parseBoolean(split, 3, true)
            isTempBackgroundModeEnabled = Helpers.parseBoolean(split, 4, false)
            //mIsAltSpeechRecognizerEnabled
            speechRecognizerType = Helpers.parseInt(split, 6, SPEECH_RECOGNIZER_SYSTEM)
            // None of the engines (e.g. kept by another version): the default one, which the settings then show as chosen.
            // Otherwise no engine is chosen there and the search falls back to the keyboard.
            if (speechRecognizerType < SPEECH_RECOGNIZER_SYSTEM || speechRecognizerType > SPEECH_RECOGNIZER_GOTEV) {
                speechRecognizerType = SPEECH_RECOGNIZER_SYSTEM
            }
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
                isKeyboardAutoShowEnabled, isTempBackgroundModeEnabled, null, speechRecognizerType,
                isTrendingSearchesEnabled, isSearchHistoryDisabled, isPopularSearchesDisabled,
                isKeyboardFixEnabled, isTypingCorrectionDisabled
            )
        )
    }

    companion object {
        const val SPEECH_RECOGNIZER_SYSTEM = 0
        const val SPEECH_RECOGNIZER_INTENT = 1
        const val SPEECH_RECOGNIZER_GOTEV = 2

        @JvmField
        val SEARCH_DATA = "search_data"

        @SuppressLint("StaticFieldLeak")
        private var instance: SearchData? = null

        @JvmStatic
        fun instance(context: Context?): SearchData =
            instance ?: SearchData(checkNotNull(context).applicationContext).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
