package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.AppPrefsEntryPoint;

import com.campsite1191.cove.di.GeneralDataEntryPoint;

import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * The changelog the in-app updater saved is shown with the version it's of only (see Settings - About)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class GeneralDataChangelogTest {
    private static final List<String> CHANGES = Arrays.asList("Fixed one thing", "Added another");

    @Before
    public void setUp() {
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
    public void installedVersion_hasItsChangelog() {
        GeneralData data = getData();
        data.setChangelog(CHANGES, "32.80.9.3");

        for (int i = 0; i < 2; i++) {
            assertEquals(CHANGES, data.getChangelog("32.80.9.3"));

            data.persistPendingData();
            data.onProfileChanged(); // read again
        }
    }

    /**
     * Another version installed (not by the in-app updater, which saves the changelog): the saved one is an older version's
     */
    @Test
    public void anotherVersion_hasNone() {
        GeneralData data = getData();
        data.setChangelog(CHANGES, "32.80.9.3");
        data.persistPendingData();
        data.onProfileChanged();

        assertNull(data.getChangelog("32.81.0.0"));
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), GeneralData.GENERAL_DATA);
        getData().onProfileChanged();
    }

    private static AppPrefs getPrefs() {
        return AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication());
    }

    private static GeneralData getData() {
        return GeneralDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
