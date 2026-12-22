package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.SentenceSubtitlesDataEntryPoint;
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
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class SentenceSubtitlesDataTest {
    private static final Account FIRST_ACCOUNT = TestAccounts.FIRST;
    private static final Account SECOND_ACCOUNT = TestAccounts.SECOND;

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        getPrefs().onAccountChanged(null); // the anonymous account
        clearSaved();
    }

    @After
    public void tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null);
        getPrefs().onAccountChanged(null);
        clearSaved();
    }

    @Test
    public void offByDefault() {
        assertFalse(getData().isEnabled());
    }

    @Test
    public void valueSurvivesRestart() {
        getData().setEnabled(true);
        getData().persistNow();
        ShadowLooper.shadowMainLooper().idle();
        restart();

        assertTrue(getData().isEnabled());
    }

    @Test
    public void eachAccountHasItsOwnValue() {
        AppPrefs prefs = getPrefs();
        SentenceSubtitlesData data = getData();

        prefs.onAccountChanged(FIRST_ACCOUNT);
        data.setEnabled(true);
        ShadowLooper.shadowMainLooper().idle(); // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT);

        // Starts from the default, not the other account's value
        assertFalse(data.isEnabled());

        prefs.onAccountChanged(FIRST_ACCOUNT);

        assertTrue(data.isEnabled());
    }

    /**
     * The player hears the change at once, and the account's value applies after a switch of accounts
     */
    @Test
    public void listenersHearChangesAndAccountSwitches() {
        AppPrefs prefs = getPrefs();
        SentenceSubtitlesData data = getData();
        int[] changes = {0};
        SentenceSubtitlesData.OnDataChange listener = () -> changes[0]++;
        data.setOnChange(listener);

        data.setEnabled(true);
        prefs.onAccountChanged(FIRST_ACCOUNT);

        assertEquals(2, changes[0]);

        data.removeOnChange(listener);
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), SentenceSubtitlesData.class.getSimpleName());
        restart();
    }

    /**
     * Reads the saved values again: what the next start does
     */
    private static void restart() {
        getPrefs().onAccountChanged(null);
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static SentenceSubtitlesData getData() {
        return SentenceSubtitlesDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
