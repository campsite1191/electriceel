package com.campsite1191.cove.presenter.dialogs;

import com.campsite1191.cove.di.GeneralDataEntryPoint;

import android.content.Context;

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup;
import com.campsite1191.cove.model.BrowseSection;
import com.campsite1191.cove.config.prefs.AiSListFilterData;
import com.campsite1191.cove.config.prefs.CollaborationsData;
import com.campsite1191.cove.config.prefs.GeneralData;
import com.campsite1191.cove.config.prefs.HideContentData;
import com.campsite1191.cove.config.prefs.HomeRowsData;
import com.campsite1191.cove.config.prefs.OldVideosData;
import com.campsite1191.cove.config.prefs.SectionFilterData;
import com.campsite1191.cove.config.prefs.WatchLaterData;
import com.campsite1191.cove.di.StreamedDataEntryPoint;
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint;
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint;
import com.campsite1191.cove.di.CollaborationsDataEntryPoint;
import com.campsite1191.cove.di.HideContentDataEntryPoint;
import com.campsite1191.cove.di.HomeRowsDataEntryPoint;
import com.campsite1191.cove.di.OldVideosDataEntryPoint;
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint;
import com.campsite1191.cove.di.WatchLaterDataEntryPoint;
import com.campsite1191.cove.di.QuickTogglePresenterEntryPoint;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData;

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
 * Which quick toggles the button has: it's shown with one, toggles it alone, opens the panel with more
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class QuickTogglePresenterTest {
    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(getContext());
        disableAll();
    }

    @After
    public void tearDown() {
        disableAll();
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void noButtonWithoutQuickToggles() {
        QuickTogglePresenter presenter = getPresenter();

        assertFalse(presenter.isEnabled());
        assertEquals(-1, presenter.getSingleToggle());
    }

    /**
     * Marked or shown, the videos of a filter of Hide or mark content wouldn't change: its quick toggle waits for Hide
     */
    @Test
    public void filterOfHideOrMarkContentNeedsHide() {
        WatchLaterData data = WatchLaterDataEntryPoint.from(getContext());
        data.setQuickToggleEnabled(true);

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCH_LATER));
        assertFalse(getPresenter().isEnabled());

        data.setMode(SectionFilterData.MODE_HIDE);

        assertTrue(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCH_LATER));
        assertEquals(QuickTogglePresenter.TOGGLE_WATCH_LATER, getPresenter().getSingleToggle());

        data.setMode(SectionFilterData.MODE_SHOW);

        assertFalse(getPresenter().isEnabled());
    }

    @Test
    public void aiNeedsAListSetToHide() {
        AiSListFilterData data = AiSListFilterDataEntryPoint.from(getContext());
        data.setQuickToggleEnabled(true);

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_AI));

        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);

        assertTrue(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_AI));
        assertEquals(QuickTogglePresenter.TOGGLE_AI, getPresenter().getSingleToggle());
    }

    /**
     * Without a watched option on, the toggle would change nothing
     */
    @Test
    public void watchedNeedsAWatchedOption() {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(true);

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED));
        assertFalse(getPresenter().isEnabled());

        MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true);

        assertTrue(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED));
        assertEquals(QuickTogglePresenter.TOGGLE_WATCHED, getPresenter().getSingleToggle());
    }

    /**
     * Each watched option the toggle turns off and on is enough
     */
    @Test
    public void eachWatchedOptionEnablesTheToggle() {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(true);
        Runnable[] options = {
                () -> MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true),
                () -> MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true),
                () -> ChannelGroupFilterDataEntryPoint.from(getContext()).setWatchedHidden(true),
                () -> OpenedVideosDataEntryPoint.from(getContext()).setHidden(true)
        };

        for (int i = 0; i < options.length; i++) {
            disableWatchedOptions();
            options[i].run();

            assertTrue("option " + i, getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED));
        }
    }

    /**
     * Notifications removes the notifications on YouTube: the toggle couldn't bring them back, it's left out
     */
    @Test
    public void notificationsAloneDontEnableTheWatchedToggle() {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(true);
        GeneralDataEntryPoint.from(getContext()).setHideWatchedFromNotificationsEnabled(true);

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED));
    }

    @Test
    public void watchedStateFollowsItsQuickToggle() {
        HideContentData data = HideContentDataEntryPoint.from(getContext());
        data.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true);
        data.setWatchedQuickToggleEnabled(true);
        data.setWatchedQuickToggleHiding(true);

        QuickTogglePresenter presenter = getPresenter();

        assertTrue(presenter.isHiding(QuickTogglePresenter.TOGGLE_WATCHED));
        assertEquals("Hiding watched videos", presenter.getState(QuickTogglePresenter.TOGGLE_WATCHED));

        data.setWatchedQuickToggleHiding(false);

        assertFalse(presenter.isHiding(QuickTogglePresenter.TOGGLE_WATCHED));
        assertTrue(MediaServiceData.instance().isWatchedQuickToggleShowing());
        assertFalse(MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_WATCHED_HOME));
        // The option stays as it's set
        assertTrue(MediaServiceData.instance().isContentHiddenInSettings(MediaServiceData.CONTENT_WATCHED_HOME));
        assertEquals("Showing watched videos", presenter.getState(QuickTogglePresenter.TOGGLE_WATCHED));
    }

    @Test
    public void severalQuickTogglesOpenThePanel() {
        enableHiding(StreamedDataEntryPoint.from(getContext()));
        enableHiding(CollaborationsDataEntryPoint.from(getContext()));
        OldVideosDataEntryPoint.from(getContext()).setQuickToggleEnabled(true);

        QuickTogglePresenter presenter = getPresenter();

        assertTrue(presenter.isEnabled());
        assertEquals(-1, presenter.getSingleToggle());
        assertTrue(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_OLD_VIDEOS));
        assertTrue(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_STREAMED));
        assertTrue(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_COLLABORATIONS));
        assertFalse(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_SHORTS));
    }

    /**
     * The state of the button (its icon and tooltip) follows the filter's quick toggle
     */
    @Test
    public void stateFollowsTheFilter() {
        CollaborationsData data = CollaborationsDataEntryPoint.from(getContext());
        enableHiding(data);

        QuickTogglePresenter presenter = getPresenter();

        assertTrue(presenter.isHiding(QuickTogglePresenter.TOGGLE_COLLABORATIONS));
        assertEquals("Hiding collaborations", presenter.getState(QuickTogglePresenter.TOGGLE_COLLABORATIONS));

        data.setQuickToggleHiding(false);

        assertFalse(presenter.isHiding(QuickTogglePresenter.TOGGLE_COLLABORATIONS));
        assertEquals("Marking collaborations", presenter.getState(QuickTogglePresenter.TOGGLE_COLLABORATIONS));
        // Still the button's toggle: the filter is set to hide
        assertEquals(QuickTogglePresenter.TOGGLE_COLLABORATIONS, presenter.getSingleToggle());
    }

    /**
     * Home is reloaded for a filter that changes one of its rows that goes by another section: the Subscriptions row, the rows of
     * the subscription groups (see VideoGroup.getFilterSectionId)
     */
    @Test
    public void homeFollowsTheSectionsOfItsRows() {
        CollaborationsData data = CollaborationsDataEntryPoint.from(getContext());
        HomeRowsData homeRows = HomeRowsDataEntryPoint.from(getContext());
        BrowseSection home = new BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0);
        BrowseSection subscriptions = new BrowseSection(MediaGroup.TYPE_SUBSCRIPTIONS, "Subscriptions", BrowseSection.TYPE_GRID, 0);
        data.setMode(SectionFilterData.MODE_SHOW);
        data.setMode(MediaGroup.TYPE_SUBSCRIPTIONS, SectionFilterData.MODE_HIDE);

        try {
            // A fresh install starts with the Subscriptions row (see HomeRowsData): the not-added case is set up here
            homeRows.setSubscriptionsAdded(false);

            assertTrue(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, subscriptions));
            assertFalse(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home));

            homeRows.setSubscriptionsAdded(true);

            assertTrue(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home));

            homeRows.setSubscriptionsAdded(false);
            homeRows.addChannelGroup("group", "Climbing");

            assertFalse(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home));

            data.setMode(SectionFilterData.SECTION_CHANNEL_GROUPS, SectionFilterData.MODE_HIDE);

            assertTrue(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home));
        } finally {
            homeRows.setSubscriptionsAdded(false);
            homeRows.removeChannelGroup("group");
        }
    }

    private static void enableHiding(SectionFilterData data) {
        data.setMode(SectionFilterData.MODE_HIDE);
        data.setQuickToggleEnabled(true);
    }

    private static void disableAll() {
        Context context = getContext();

        for (SectionFilterData data : new SectionFilterData[] {WatchLaterDataEntryPoint.from(context), StreamedDataEntryPoint.from(context),
                CollaborationsDataEntryPoint.from(context)}) {
            data.setMode(SectionFilterData.MODE_MARK);
            data.setQuickToggleEnabled(false);
            data.setQuickToggleHiding(true);
        }

        AiSListFilterData aiData = AiSListFilterDataEntryPoint.from(context);
        aiData.setQuickToggleEnabled(false);
        aiData.setQuickToggleHiding(true);
        for (int list : new int[] {AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST}) {
            aiData.setMarkMode(list, AiSListFilterData.MARK_MODE_OFF);
            aiData.setEverythingEnabled(list, false);
            for (int section = 0; section < AiSListFilterData.SECTION_COUNT; section++) {
                aiData.setHideEnabled(list, section, false);
            }
        }

        OldVideosDataEntryPoint.from(context).setQuickToggleEnabled(false);
        MediaServiceData.instance().setShortsQuickToggleEnabled(false);
        // The account's copy too (see HideContentData)
        HideContentData hideContentData = HideContentDataEntryPoint.from(context);
        hideContentData.setWatchedQuickToggleEnabled(false);
        hideContentData.setWatchedQuickToggleHiding(false);
        disableWatchedOptions();
        GeneralDataEntryPoint.from(context).setHideWatchedFromNotificationsEnabled(false);
    }

    private static void disableWatchedOptions() {
        Context context = getContext();

        HideContentDataEntryPoint.from(context).setContentHidden(MediaServiceData.CONTENT_WATCHED_ALL, false);
        ChannelGroupFilterDataEntryPoint.from(context).setWatchedHidden(false);
        OpenedVideosDataEntryPoint.from(context).setHidden(false);
    }

    private static QuickTogglePresenter getPresenter() {
        return QuickTogglePresenterEntryPoint.from(getContext());
    }

    private static Context getContext() {
        return RuntimeEnvironment.getApplication();
    }
}
