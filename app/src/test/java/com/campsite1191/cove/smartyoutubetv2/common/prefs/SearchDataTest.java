package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.SearchDataEntryPoint;
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.util.prefs.GlobalPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class SearchDataTest {
    private static final String SEARCH_DATA = "search_data";
    private static Account sAccount;

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        selectAccount(null); // the anonymous account
        clearSaved();
    }

    @After
    public void tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null);
        selectAccount(null);
        clearSaved();
    }

    @Test
    public void keyboardShowsAutomaticallyByDefault() {
        assertTrue(getData().isKeyboardAutoShowEnabled());
    }

    @Test
    public void keyboardAutoShowOffSurvivesRestart() {
        getData().setKeyboardAutoShowEnabled(false);
        restart();

        assertFalse(getData().isKeyboardAutoShowEnabled());
    }

    /**
     * Every value is saved when any one is set
     */
    @Test
    public void keyboardAutoShowStaysOnWhenAnotherValueIsSaved() {
        getData().setFocusOnResultsEnabled(false);
        restart();

        assertTrue(getData().isKeyboardAutoShowEnabled());
        assertFalse(getData().isFocusOnResultsEnabled());
    }

    @Test
    public void typingCorrectionIsOffByDefault() {
        assertTrue(getData().isTypingCorrectionDisabled());
    }

    @Test
    public void typingCorrectionOnSurvivesRestart() {
        getData().setTypingCorrectionDisabled(false);
        restart();

        assertFalse(getData().isTypingCorrectionDisabled());
    }

    /**
     * Every value is saved when any one is set
     */
    @Test
    public void typingCorrectionStaysOffWhenAnotherValueIsSaved() {
        getData().setFocusOnResultsEnabled(false);
        restart();

        assertTrue(getData().isTypingCorrectionDisabled());
        assertFalse(getData().isFocusOnResultsEnabled());
    }

    @Test
    public void eachAccountHasItsOwnValues() {
        SearchData data = getData();

        selectAccount(TestAccounts.FIRST);
        data.setKeyboardAutoShowEnabled(false);
        data.setSpeechRecognizerType(SearchData.SPEECH_RECOGNIZER_GOTEV);

        selectAccount(TestAccounts.SECOND);

        // Starts from the defaults, not the other account's
        assertTrue(data.isKeyboardAutoShowEnabled());
        assertEquals(SearchData.SPEECH_RECOGNIZER_SYSTEM, data.getSpeechRecognizerType());

        data.setSearchHistoryDisabled(true);

        selectAccount(TestAccounts.FIRST);

        assertFalse(data.isKeyboardAutoShowEnabled());
        assertEquals(SearchData.SPEECH_RECOGNIZER_GOTEV, data.getSpeechRecognizerType());
        assertFalse(data.isSearchHistoryDisabled());

        selectAccount(TestAccounts.SECOND);

        assertTrue(data.isSearchHistoryDisabled());
    }

    private static void restart() {
        // Reads the saved values again, as the next start does, for the same account
        getPrefs().onAccountChanged(sAccount);
    }

    private static void selectAccount(Account account) {
        sAccount = account;
        getPrefs().onAccountChanged(account);
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), SEARCH_DATA);
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static SearchData getData() {
        return SearchDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
