package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.PlayerDataEntryPoint;

import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper;
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager;
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.util.prefs.GlobalPreferences;

import java.util.Collections;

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

/**
 * The mode kept after the player is the app's, the AFR and the keep option the account's (see PlayerData#clearKeptModeIfOff)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class PlayerDataKeepModeTest {
    private static final Mode MODE_24HZ = new Mode(3, 3840, 2160, 24f);
    private boolean mSavedAfrEnabled;
    private boolean mSavedKeepMode;

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        mSavedAfrEnabled = getData().isAfrEnabled();
        mSavedKeepMode = getData().isAfrKeepModeEnabled();
    }

    @After
    public void tearDown() {
        getData().setAfrEnabled(mSavedAfrEnabled);
        getData().setAfrKeepModeEnabled(mSavedKeepMode);
        getData().setAfrKeepModeMinRate(0);
        getData().setAfrSkipFrameRate(48_000, false);
        getData().setAfrSkipRefreshRate(47_952, false);
        getData().setAfrSkipRefreshRate(24_000, false);
        ShadowLooper.shadowMainLooper().idle();
        ModeSyncManager.instance().clearKeptMode();
        AutoFrameRateHelper.resetForTesting();
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void anAccountWithTheKeepOptionOffLetsGoOfTheKeptMode() {
        keep(true);
        getData().setAfrKeepModeEnabled(false);

        getData().onProfileChanged();
        ShadowLooper.shadowMainLooper().idle();

        assertFalse(ModeSyncManager.instance().isKeepingMode());
    }

    @Test
    public void anAccountWithTheAfrOffLetsGoOfTheKeptMode() {
        keep(true);
        getData().setAfrEnabled(false);
        ShadowLooper.shadowMainLooper().idle(); // saved

        getData().onProfileChanged();
        ShadowLooper.shadowMainLooper().idle();

        assertFalse(ModeSyncManager.instance().isKeepingMode());
    }

    /**
     * The kept mode below the account's lowest rate kept is let go
     */
    @Test
    public void anAccountWithAHigherLowestRateLetsGoOfTheKeptMode() {
        keep(true);
        getData().setAfrKeepModeMinRate(50);

        getData().onProfileChanged();
        ShadowLooper.shadowMainLooper().idle();

        assertFalse(ModeSyncManager.instance().isKeepingMode());
    }

    /**
     * The kept mode at a refresh rate the account skips is let go
     */
    @Test
    public void anAccountSkippingTheKeptRateLetsGoOfTheKeptMode() {
        keep(true);
        getData().setAfrSkipRefreshRate(24_000, true);

        getData().onProfileChanged();
        ShadowLooper.shadowMainLooper().idle();

        assertFalse(ModeSyncManager.instance().isKeepingMode());
    }

    @Test
    public void theLowestRateAndTheSkippedRatesAreSaved() {
        getData().setAfrKeepModeMinRate(48);
        getData().setAfrSkipFrameRate(48_000, true);
        getData().setAfrSkipRefreshRate(47_952, true);
        getData().setAfrSkipRefreshRate(23_976, true);
        getData().setAfrSkipRefreshRate(23_976, false);

        getData().onProfileChanged();

        assertEquals(48, getData().getAfrKeepModeMinRate());
        assertEquals(Collections.singletonList(48_000), getData().getAfrSkipFrameRates());
        assertEquals(Collections.singletonList(47_952), getData().getAfrSkipRefreshRates());
    }

    @Test
    public void anAccountKeepingTheModeKeepsIt() {
        keep(true);

        getData().onProfileChanged();
        ShadowLooper.shadowMainLooper().idle();

        assertTrue(ModeSyncManager.instance().isKeepingMode());
    }

    private static void keep(boolean keepMode) {
        getData().setAfrEnabled(true);
        getData().setAfrKeepModeEnabled(keepMode);
        ShadowLooper.shadowMainLooper().idle(); // saved
        ModeSyncManager.instance().keepMode(MODE_24HZ);
    }

    private static PlayerData getData() {
        return PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
