package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.ShowsDataEntryPoint;
import com.campsite1191.cove.di.TopChannelsDataEntryPoint;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class TopChannelsDataTest {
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
    public void shownByDefaultInEverySection() {
        TopChannelsData data = getData();

        assertEquals(TopChannelsData.MODE_SHOW, data.getMode());
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.getMarkColor());
        assertEquals(TopChannelsData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME));
        assertEquals(TopChannelsData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS));
        assertFalse(data.isEnabled(MediaGroup.TYPE_HOME));
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME));
    }

    @Test
    public void savedApartFromShows() {
        TopChannelsData topChannels = getData();
        ShowsData shows = ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication());

        topChannels.setMode(TopChannelsData.MODE_HIDE);
        topChannels.setMode(MediaGroup.TYPE_GAMING, TopChannelsData.MODE_SHOW);
        shows.setMode(MediaGroup.TYPE_GAMING, ShowsData.MODE_MARK);
        topChannels.setMarkColor(AiSListFilterData.MARK_COLOR_RED);

        assertEquals(TopChannelsData.MODE_HIDE, topChannels.getMode());
        assertEquals(TopChannelsData.MODE_HIDE, topChannels.getMode(MediaGroup.TYPE_HOME));
        assertEquals(TopChannelsData.MODE_SHOW, topChannels.getMode(MediaGroup.TYPE_GAMING));
        assertEquals(ShowsData.MODE_MARK, shows.getMode());
        assertEquals(ShowsData.MODE_MARK, shows.getMode(MediaGroup.TYPE_GAMING));
        assertEquals(ShowsData.MODE_SHOW, shows.getMode(MediaGroup.TYPE_HOME));
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, shows.getMarkColor());
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), TopChannelsData.class.getSimpleName());
        TestAccounts.clearSaved(getPrefs(), ShowsData.class.getSimpleName());
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static TopChannelsData getData() {
        return TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
