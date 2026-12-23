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
        Utils.sHandler.removeCallbacksAndMessages(null)
        selectAccount(null)
        clearSaved()
    }

    @Test
    fun keyboardShowsAutomaticallyByDefault() {
        assertTrue(getData().isKeyboardAutoShowEnabled)
    }

    @Test
    fun keyboardAutoShowOffSurvivesRestart() {
        getData().isKeyboardAutoShowEnabled = false
        restart()

        assertFalse(getData().isKeyboardAutoShowEnabled)
    }

    /**
     * Every value is saved when any one is set
     */
    @Test
    fun keyboardAutoShowStaysOnWhenAnotherValueIsSaved() {
        getData().isFocusOnResultsEnabled = false
        restart()

        assertTrue(getData().isKeyboardAutoShowEnabled)
        assertFalse(getData().isFocusOnResultsEnabled)
    }

    @Test
    fun typingCorrectionIsOffByDefault() {
        assertTrue(getData().isTypingCorrectionDisabled)
    }

    @Test
    fun typingCorrectionOnSurvivesRestart() {
        getData().isTypingCorrectionDisabled = false
        restart()

        assertFalse(getData().isTypingCorrectionDisabled)
    }

    /**
     * Every value is saved when any one is set
     */
    @Test
    fun typingCorrectionStaysOffWhenAnotherValueIsSaved() {
        getData().isFocusOnResultsEnabled = false
        restart()

        assertTrue(getData().isTypingCorrectionDisabled)
        assertFalse(getData().isFocusOnResultsEnabled)
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val data = getData()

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
            getPrefs().onAccountChanged(selectedAccount)
        }

        private fun selectAccount(account: Account?) {
            selectedAccount = account
            getPrefs().onAccountChanged(account)
        }

        /**
         * AppPrefs outlives the test, so do the saved values
         */
        private fun clearSaved() {
            TestAccounts.clearSaved(getPrefs(), SEARCH_DATA)
            getPrefs().onAccountChanged(null) // reads the cleared values again
        }

        private fun getPrefs(): AppPrefs {
            return AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
        }

        private fun getData(): SearchData {
            return SearchDataEntryPoint.from(RuntimeEnvironment.getApplication())
        }
    }
}
