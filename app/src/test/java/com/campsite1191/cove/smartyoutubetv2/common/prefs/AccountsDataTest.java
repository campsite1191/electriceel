package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.AccountsDataEntryPoint;
import com.campsite1191.cove.util.helpers.Helpers;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.util.prefs.GlobalPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Hide None (User interface > Skins): the account button of the classic skin never switches to no account. Kept for the
 * device, with the other account settings.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class AccountsDataTest {
    private static final String ACCOUNTS_DATA = "accounts_data";

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        getPrefs().setData(ACCOUNTS_DATA, "");
    }

    @After
    public void tearDown() {
        getPrefs().setData(ACCOUNTS_DATA, "");
        getPrefs().onAccountChanged(null); // reads the cleared values again
        // AppPrefs outlives the test: the listener of this application must not keep reading in the next one
        getPrefs().removeListenersOfType(AccountsData.class);
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void noneShownByDefault() {
        assertFalse(getData().isNoneAccountHidden());
    }

    @Test
    public void hiddenNoneKeptAfterRestart() {
        getData().setNoneAccountHidden(true);
        restart();

        assertTrue(getData().isNoneAccountHidden());
    }

    @Test
    public void shownNoneKeptAfterRestart() {
        getData().setNoneAccountHidden(true);
        getData().setNoneAccountHidden(false);
        restart();

        assertFalse(getData().isNoneAccountHidden());
    }

    /**
     * Its own field: the account selection on boot is kept apart
     */
    @Test
    public void selectionOnBootKeptApart() {
        getData().selectAccountOnBoot(true);
        getData().setNoneAccountHidden(true);
        getData().selectAccountOnBoot(false);
        restart();

        assertTrue(getData().isNoneAccountHidden());
        assertFalse(getData().isSelectAccountOnBootEnabled());
    }

    /**
     * Saved by a version without it: the selection on boot, the two unused fields and the passwords (none)
     */
    @Test
    public void noneShownWithOldData() {
        getPrefs().setData(ACCOUNTS_DATA, Helpers.mergeData(true, null, null, Helpers.mergeArray()));
        restart();

        assertFalse(getData().isNoneAccountHidden());
        assertTrue(getData().isSelectAccountOnBootEnabled());
    }

    /**
     * A restart reads the saved data again, as when the app starts.
     */
    private static void restart() {
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static AccountsData getData() {
        return AccountsDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
