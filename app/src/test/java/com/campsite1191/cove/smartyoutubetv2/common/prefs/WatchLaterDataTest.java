package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.CollaborationsDataEntryPoint;
import com.campsite1191.cove.di.WatchLaterDataEntryPoint;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup;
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

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class WatchLaterDataTest {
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
        getPrefs().onAccountChanged(null); // the anonymous account
        clearSaved();
    }

    @Test
    public void markedByDefaultInEverySection() {
        WatchLaterData data = getData();

        assertEquals(WatchLaterData.MODE_MARK, data.getMode());
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, data.getMarkColor());
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME));
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS));
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_GAMING));
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME));
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HISTORY));
    }

    @Test
    public void savedApartFromCollaborations() {
        WatchLaterData watchLater = getData();
        CollaborationsData collaborations = CollaborationsDataEntryPoint.from(RuntimeEnvironment.getApplication());

        watchLater.setMode(WatchLaterData.MODE_HIDE);
        watchLater.setMode(MediaGroup.TYPE_GAMING, WatchLaterData.MODE_SHOW);
        watchLater.setMarkColor(AiSListFilterData.MARK_COLOR_RED);
        collaborations.setMode(CollaborationsData.MODE_MARK);

        assertEquals(WatchLaterData.MODE_HIDE, watchLater.getMode());
        assertEquals(CollaborationsData.MODE_MARK, collaborations.getMode());
        assertEquals(WatchLaterData.MODE_SHOW, watchLater.getMode(MediaGroup.TYPE_GAMING));
        assertEquals(CollaborationsData.MODE_MARK, collaborations.getMode(MediaGroup.TYPE_GAMING));
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, collaborations.getMarkColor());
    }

    @Test
    public void valuesSurviveRestart() {
        WatchLaterData data = getData();

        data.setMode(WatchLaterData.MODE_MARK);
        data.setMode(MediaGroup.TYPE_HOME, WatchLaterData.MODE_SHOW);
        data.setMode(MediaGroup.TYPE_GAMING, WatchLaterData.MODE_HIDE);
        data.persistNow();
        ShadowLooper.shadowMainLooper().idle();
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        WatchLaterData restored = getData();

        assertEquals(WatchLaterData.MODE_HIDE, restored.getMode());
        assertEquals(WatchLaterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME));
        assertEquals(WatchLaterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_GAMING));
        assertEquals(WatchLaterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS));
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), WatchLaterData.class.getSimpleName());
        TestAccounts.clearSaved(getPrefs(), CollaborationsData.class.getSimpleName());
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static WatchLaterData getData() {
        return WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
