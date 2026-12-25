package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SearchDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        selectAccount(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        selectAccount(null)
        clearSaved()
    }

    @Test
    fun keyboardShowsAutomaticallyByDefault() {
        assertTrue(dataProp.isKeyboardAutoShowEnabled)
    }

    @Test
    fun keyboardAutoShowOffSurvivesRestart() {
        dataProp.isKeyboardAutoShowEnabled = false
        restart()

        assertFalse(dataProp.isKeyboardAutoShowEnabled)
    }

    /**
     * Every value is saved when any one is set
     */
    @Test
    fun keyboardAutoShowStaysOnWhenAnotherValueIsSaved() {
        dataProp.isFocusOnResultsEnabled = false
        restart()

        assertTrue(dataProp.isKeyboardAutoShowEnabled)
        assertFalse(dataProp.isFocusOnResultsEnabled)
    }

    @Test
    fun typingCorrectionIsOffByDefault() {
        assertTrue(dataProp.isTypingCorrectionDisabled)
    }

    @Test
    fun typingCorrectionOnSurvivesRestart() {
        dataProp.isTypingCorrectionDisabled = false
        restart()

        assertFalse(dataProp.isTypingCorrectionDisabled)
    }

    /**
     * Every value is saved when any one is set
     */
    @Test
    fun typingCorrectionStaysOffWhenAnotherValueIsSaved() {
        dataProp.isFocusOnResultsEnabled = false
        restart()

        assertTrue(dataProp.isTypingCorrectionDisabled)
        assertFalse(dataProp.isFocusOnResultsEnabled)
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val data = dataProp

        selectAccount(TestAccounts.FIRST)
        data.isKeyboardAutoShowEnabled = false
        data.speechRecognizerType = SearchData.SPEECH_RECOGNIZER_GOTEV

        selectAccount(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's
        assertTrue(data.isKeyboardAutoShowEnabled)
        assertEquals(SearchData.SPEECH_RECOGNIZER_SYSTEM, data.speechRecognizerType)

        data.isSearchHistoryDisabled = true

        selectAccount(TestAccounts.FIRST)

        assertFalse(data.isKeyboardAutoShowEnabled)
        assertEquals(SearchData.SPEECH_RECOGNIZER_GOTEV, data.speechRecognizerType)
        assertFalse(data.isSearchHistoryDisabled)

        selectAccount(TestAccounts.SECOND)

        assertTrue(data.isSearchHistoryDisabled)
    }

    private companion object {
        private const val SEARCH_DATA = "search_data"
        private var selectedAccount: Account? = null

        private fun restart() {
            // Reads the saved values again, as the next start does, for the same account
            prefsValue.onAccountChanged(selectedAccount)
        }

        private fun selectAccount(account: Account?) {
            selectedAccount = account
            prefsValue.onAccountChanged(account)
        }

        /**
         * AppPrefs outlives the test, so do the saved values
         */
        private fun clearSaved() {
            TestAccounts.clearSaved(prefsValue, SEARCH_DATA)
            prefsValue.onAccountChanged(null) // reads the cleared values again
        }

        private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private val dataProp: SearchData get() = SearchDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
