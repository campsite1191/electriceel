package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.EndScreenDataEntryPoint;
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
public class EndScreenDataTest {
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
        assertFalse(getData().isShowEnabled());
    }

    @Test
    public void valueSurvivesRestart() {
        getData().setShowEnabled(false);
        getData().persistNow();
        ShadowLooper.shadowMainLooper().idle();
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        assertFalse(getData().isShowEnabled());
    }

    @Test
    public void eachAccountHasItsOwnValue() {
        AppPrefs prefs = getPrefs();
        EndScreenData data = getData();

        prefs.onAccountChanged(FIRST_ACCOUNT);
        data.setShowEnabled(true);
        ShadowLooper.shadowMainLooper().idle(); // saved before the account changes

        prefs.onAccountChanged(SECOND_ACCOUNT);

        // Starts from the default, not the other account's value
        assertFalse(data.isShowEnabled());

        prefs.onAccountChanged(FIRST_ACCOUNT);

        assertTrue(data.isShowEnabled());
    }

    /**
     * The player hides the cards as soon as the switch is turned off, and the account's value applies after a switch of accounts
     */
    @Test
    public void listenersHearChangesAndAccountSwitches() {
        AppPrefs prefs = getPrefs();
        EndScreenData data = getData();
        int[] changes = {0};
        EndScreenData.OnDataChange listener = () -> changes[0]++;
        data.setOnChange(listener);

        data.setShowEnabled(false);
        prefs.onAccountChanged(FIRST_ACCOUNT);

        assertEquals(2, changes[0]);

        data.removeOnChange(listener);
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), EndScreenData.class.getSimpleName());
        getPrefs().onAccountChanged(null); // reads the cleared values again: what the next start does
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static EndScreenData getData() {
        return EndScreenDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
