package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.OpenedVideosDataEntryPoint;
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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class OpenedVideosDataTest {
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
    public void openedVideosAreShownByDefault() {
        assertFalse(getData().isHidden());
    }

    @Test
    public void valueSurvivesRestart() {
        getData().setHidden(true);
        ShadowLooper.shadowMainLooper().idle(); // saved right away
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        assertTrue(getData().isHidden());
    }

    @Test
    public void eachAccountHasItsOwnValue() {
        AppPrefs prefs = getPrefs();
        OpenedVideosData data = getData();

        prefs.onAccountChanged(TestAccounts.FIRST);
        data.setHidden(true);
        ShadowLooper.shadowMainLooper().idle(); // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND);

        // Starts from the default, not the other account's value
        assertFalse(data.isHidden());

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertTrue(data.isHidden());
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), OpenedVideosData.class.getSimpleName());
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static OpenedVideosData getData() {
        return OpenedVideosDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
