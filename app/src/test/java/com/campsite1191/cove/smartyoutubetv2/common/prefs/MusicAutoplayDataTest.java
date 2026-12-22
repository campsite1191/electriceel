package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.MusicAutoplayDataEntryPoint;
import com.campsite1191.cove.playback.models.manager.PlayerConstants;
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
public class MusicAutoplayDataTest {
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
    public void offByDefaultWithMusicPlayingContinuously() {
        assertFalse(getData().isEnabled());
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getData().getMusicPlaybackMode());
    }

    @Test
    public void valuesSurviveRestart() {
        getData().setEnabled(true);
        getData().setMusicPlaybackMode(PlayerConstants.PLAYBACK_MODE_PAUSE);
        ShadowLooper.shadowMainLooper().idle(); // saved right away
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        assertTrue(getData().isEnabled());
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getData().getMusicPlaybackMode());
    }

    /**
     * The values not set yet are saved as "null" when a later one is set
     */
    @Test
    public void enabledStaysOffWhenOnlyTheModeIsSaved() {
        getData().setMusicPlaybackMode(PlayerConstants.PLAYBACK_MODE_ONE);
        ShadowLooper.shadowMainLooper().idle();
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        assertFalse(getData().isEnabled());
        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getData().getMusicPlaybackMode());
    }

    @Test
    public void unknownModeFallsBackToPlayingContinuously() {
        getData().setMusicPlaybackMode(42);

        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getData().getMusicPlaybackMode());
    }

    @Test
    public void eachAccountHasItsOwnValue() {
        AppPrefs prefs = getPrefs();
        MusicAutoplayData data = getData();

        prefs.onAccountChanged(TestAccounts.FIRST);
        data.setEnabled(true);
        ShadowLooper.shadowMainLooper().idle(); // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND);

        // Starts from the default, not the other account's value
        assertFalse(data.isEnabled());

        data.setMusicPlaybackMode(PlayerConstants.PLAYBACK_MODE_PAUSE);
        ShadowLooper.shadowMainLooper().idle();

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertTrue(data.isEnabled());
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, data.getMusicPlaybackMode());

        prefs.onAccountChanged(TestAccounts.SECOND);

        assertFalse(data.isEnabled());
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, data.getMusicPlaybackMode());
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), MusicAutoplayData.class.getSimpleName());
        getPrefs().onAccountChanged(null); // reads the cleared values again: what the next start does
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static MusicAutoplayData getData() {
        return MusicAutoplayDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
