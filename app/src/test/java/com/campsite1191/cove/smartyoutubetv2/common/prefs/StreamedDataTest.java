package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.ShowsDataEntryPoint;
import com.campsite1191.cove.di.StreamedDataEntryPoint;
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
public class StreamedDataTest {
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
    public void markedInPurpleByDefaultInEverySection() {
        StreamedData data = getData();

        assertEquals(StreamedData.MODE_MARK, data.getMode());
        assertEquals(AiSListFilterData.MARK_COLOR_PURPLE, data.getMarkColor());
        assertEquals(StreamedData.MODE_MARK, data.getMode(MediaGroup.TYPE_HOME));
        assertEquals(StreamedData.MODE_MARK, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS));
        assertEquals(StreamedData.MODE_MARK, data.getMode(MediaGroup.TYPE_SEARCH));
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME));
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME));
    }

    /**
     * The Live section, where every video is a stream, isn't one of the setting's sections
     */
    @Test
    public void liveSectionIsntFiltered() {
        StreamedData data = getData();

        data.setMode(StreamedData.MODE_HIDE);
        data.setMode(MediaGroup.TYPE_LIVE, StreamedData.MODE_HIDE);

        assertFalse(data.isFilteredSection(MediaGroup.TYPE_LIVE));
        assertEquals(StreamedData.MODE_SHOW, data.getMode(MediaGroup.TYPE_LIVE));
        assertFalse(data.isEnabled(MediaGroup.TYPE_LIVE));
        assertTrue(data.isFilteredSection(MediaGroup.TYPE_SUBSCRIPTIONS));
    }

    @Test
    public void savedApartFromShows() {
        StreamedData streamed = getData();
        ShowsData shows = ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication());

        streamed.setMode(StreamedData.MODE_HIDE);
        streamed.setMode(MediaGroup.TYPE_GAMING, StreamedData.MODE_SHOW);
        streamed.setMarkColor(AiSListFilterData.MARK_COLOR_RED);

        assertEquals(StreamedData.MODE_HIDE, streamed.getMode());
        assertEquals(StreamedData.MODE_SHOW, streamed.getMode(MediaGroup.TYPE_GAMING));
        assertEquals(ShowsData.MODE_SHOW, shows.getMode());
        assertEquals(ShowsData.MODE_SHOW, shows.getMode(MediaGroup.TYPE_HOME));
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, shows.getMarkColor());
    }

    /**
     * A picked color wins over the purple default after a restart
     */
    @Test
    public void colorSurvivesRestart() {
        StreamedData data = getData();

        data.setMarkColor(AiSListFilterData.MARK_COLOR_BLUE);
        data.persistNow();
        ShadowLooper.shadowMainLooper().idle();
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, getData().getMarkColor());
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), StreamedData.class.getSimpleName());
        TestAccounts.clearSaved(getPrefs(), ShowsData.class.getSimpleName());
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static StreamedData getData() {
        return StreamedDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
