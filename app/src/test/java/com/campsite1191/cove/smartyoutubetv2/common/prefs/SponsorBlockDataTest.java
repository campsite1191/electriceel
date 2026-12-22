package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.SponsorBlockDataEntryPoint;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment;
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
public class SponsorBlockDataTest {
    private static final String CHANNEL_ID = "UCchannel";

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
    public void eachAccountHasItsOwnSettings() {
        AppPrefs prefs = getPrefs();
        SponsorBlockData data = getData();

        prefs.onAccountChanged(TestAccounts.FIRST);
        data.setAction(SponsorSegment.CATEGORY_SPONSOR, SponsorBlockData.ACTION_SHOW_DIALOG);

        prefs.onAccountChanged(TestAccounts.SECOND);

        // Starts from the defaults, not the other account's
        assertEquals(SponsorBlockData.ACTION_SKIP_WITH_TOAST, data.getAction(SponsorSegment.CATEGORY_SPONSOR));

        data.setIgnoredDurationMs(10_000);

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertEquals(SponsorBlockData.ACTION_SHOW_DIALOG, data.getAction(SponsorSegment.CATEGORY_SPONSOR));
        assertEquals(5_000, data.getIgnoredDurationMs());

        prefs.onAccountChanged(TestAccounts.SECOND);

        assertEquals(10_000, data.getIgnoredDurationMs());
    }

    @Test
    public void actionsSurviveRestart() {
        getData().setAction(SponsorSegment.CATEGORY_INTRO, SponsorBlockData.ACTION_DO_NOTHING);

        // Reads the saved values again: what the next start does
        getData().onProfileChanged();

        assertEquals(SponsorBlockData.ACTION_DO_NOTHING, getData().getAction(SponsorSegment.CATEGORY_INTRO));
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), SponsorBlockData.SPONSOR_BLOCK_DATA);
        getData().onProfileChanged();
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static SponsorBlockData getData() {
        return SponsorBlockDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
