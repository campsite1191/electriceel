package com.campsite1191.cove.presenter.dialogs

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.HideContentData
import com.campsite1191.cove.config.prefs.HomeRowsData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.di.HomeRowsDataEntryPoint
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.di.QuickTogglePresenterEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Which quick toggles the button has: it's shown with one, toggles it alone, opens the panel with more
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class QuickTogglePresenterTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(getContext())
        disableAll()
    }

    @After
    fun tearDown() {
        disableAll()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun noButtonWithoutQuickToggles() {
        val presenter = getPresenter()

        assertFalse(presenter.isEnabled())
        assertEquals(-1, presenter.getSingleToggle())
    }

    /**
     * Marked or shown, the videos of a filter of Hide or mark content wouldn't change: its quick toggle waits for Hide
     */
    @Test
    fun filterOfHideOrMarkContentNeedsHide() {
        val data = WatchLaterDataEntryPoint.from(getContext())
        data.applyQuickToggleEnabled(true)

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCH_LATER))
        assertFalse(getPresenter().isEnabled())

        data.applyMode(SectionFilterData.MODE_HIDE)

        assertTrue(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCH_LATER))
        assertEquals(QuickTogglePresenter.TOGGLE_WATCH_LATER, getPresenter().getSingleToggle())

        data.applyMode(SectionFilterData.MODE_SHOW)

        assertFalse(getPresenter().isEnabled())
    }

    @Test
    fun aiNeedsAListSetToHide() {
        val data = AiSListFilterDataEntryPoint.from(getContext())
        data.applyQuickToggleEnabled(true)

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_AI))

        data.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)

        assertTrue(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_AI))
        assertEquals(QuickTogglePresenter.TOGGLE_AI, getPresenter().getSingleToggle())
    }

    /**
     * Without a watched option on, the toggle would change nothing
     */
    @Test
    fun watchedNeedsAWatchedOption() {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(true)

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED))
        assertFalse(getPresenter().isEnabled())

        MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true)

        assertTrue(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED))
        assertEquals(QuickTogglePresenter.TOGGLE_WATCHED, getPresenter().getSingleToggle())
    }

    /**
     * Each watched option the toggle turns off and on is enough
     */
    @Test
    fun eachWatchedOptionEnablesTheToggle() {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(true)
        val options = arrayOf(
            Runnable { MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true) },
            Runnable { MediaServiceData.instance().setContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS, true) },
            Runnable { ChannelGroupFilterDataEntryPoint.from(getContext()).applyWatchedHidden(true) },
            Runnable { OpenedVideosDataEntryPoint.from(getContext()).isHidden = true }
        )

        for (i in options.indices) {
            disableWatchedOptions()
            options[i].run()

            assertTrue("option $i", getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED))
        }
    }

    /**
     * Notifications removes the notifications on YouTube: the toggle couldn't bring them back, it's left out
     */
    @Test
    fun notificationsAloneDontEnableTheWatchedToggle() {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(true)
        GeneralDataEntryPoint.from(getContext()).isHideWatchedFromNotificationsEnabled = true

        assertFalse(getPresenter().isToggleEnabled(QuickTogglePresenter.TOGGLE_WATCHED))
    }

    @Test
    fun watchedStateFollowsItsQuickToggle() {
        val data = HideContentDataEntryPoint.from(getContext())
        data.setContentHidden(MediaServiceData.CONTENT_WATCHED_HOME, true)
        data.applyWatchedQuickToggleEnabled(true)
        data.applyWatchedQuickToggleHiding(true)

        val presenter = getPresenter()

        assertTrue(presenter.isHiding(QuickTogglePresenter.TOGGLE_WATCHED))
        assertEquals("Hiding watched videos", presenter.getState(QuickTogglePresenter.TOGGLE_WATCHED))

        data.applyWatchedQuickToggleHiding(false)

        assertFalse(presenter.isHiding(QuickTogglePresenter.TOGGLE_WATCHED))
        assertTrue(MediaServiceData.instance().isWatchedQuickToggleShowing())
        assertFalse(MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_WATCHED_HOME))
        // The option stays as it's set
        assertTrue(MediaServiceData.instance().isContentHiddenInSettings(MediaServiceData.CONTENT_WATCHED_HOME))
        assertEquals("Showing watched videos", presenter.getState(QuickTogglePresenter.TOGGLE_WATCHED))
    }

    @Test
    fun severalQuickTogglesOpenThePanel() {
        enableHiding(StreamedDataEntryPoint.from(getContext()))
        enableHiding(CollaborationsDataEntryPoint.from(getContext()))
        OldVideosDataEntryPoint.from(getContext()).applyQuickToggleEnabled(true)

        val presenter = getPresenter()

        assertTrue(presenter.isEnabled())
        assertEquals(-1, presenter.getSingleToggle())
        assertTrue(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_OLD_VIDEOS))
        assertTrue(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_STREAMED))
        assertTrue(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_COLLABORATIONS))
        assertFalse(presenter.isToggleEnabled(QuickTogglePresenter.TOGGLE_SHORTS))
    }

    /**
     * The state of the button (its icon and tooltip) follows the filter's quick toggle
     */
    @Test
    fun stateFollowsTheFilter() {
        val data = CollaborationsDataEntryPoint.from(getContext())
        enableHiding(data)

        val presenter = getPresenter()

        assertTrue(presenter.isHiding(QuickTogglePresenter.TOGGLE_COLLABORATIONS))
        assertEquals("Hiding collaborations", presenter.getState(QuickTogglePresenter.TOGGLE_COLLABORATIONS))

        data.applyQuickToggleHiding(false)

        assertFalse(presenter.isHiding(QuickTogglePresenter.TOGGLE_COLLABORATIONS))
        assertEquals("Marking collaborations", presenter.getState(QuickTogglePresenter.TOGGLE_COLLABORATIONS))
        // Still the button's toggle: the filter is set to hide
        assertEquals(QuickTogglePresenter.TOGGLE_COLLABORATIONS, presenter.getSingleToggle())
    }

    /**
     * Home is reloaded for a filter that changes one of its rows that goes by another section: the Subscriptions row, the rows of
     * the subscription groups (see VideoGroup.getFilterSectionId)
     */
    @Test
    fun homeFollowsTheSectionsOfItsRows() {
        val data = CollaborationsDataEntryPoint.from(getContext())
        val homeRows = HomeRowsDataEntryPoint.from(getContext())
        val home = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)
        val subscriptions = BrowseSection(MediaGroup.TYPE_SUBSCRIPTIONS, "Subscriptions", BrowseSection.TYPE_GRID, 0)
        data.applyMode(SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_SUBSCRIPTIONS, SectionFilterData.MODE_HIDE)

        try {
            // A fresh install starts with the Subscriptions row (see HomeRowsData): the not-added case is set up here
            homeRows.applySubscriptionsAdded(false)

            assertTrue(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, subscriptions))
            assertFalse(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home))

            homeRows.applySubscriptionsAdded(true)

            assertTrue(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home))

            homeRows.applySubscriptionsAdded(false)
            homeRows.addChannelGroup("group", "Climbing")

            assertFalse(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home))

            data.setMode(SectionFilterData.SECTION_CHANNEL_GROUPS, SectionFilterData.MODE_HIDE)

            assertTrue(getPresenter().appliesTo(QuickTogglePresenter.TOGGLE_COLLABORATIONS, home))
        } finally {
            homeRows.applySubscriptionsAdded(false)
            homeRows.removeChannelGroup("group")
        }
    }

    companion object {
        private fun enableHiding(data: SectionFilterData) {
            data.applyMode(SectionFilterData.MODE_HIDE)
            data.applyQuickToggleEnabled(true)
        }

        private fun disableAll() {
            val context = getContext()

            for (
            data in arrayOf<SectionFilterData>(
                WatchLaterDataEntryPoint.from(context),
                StreamedDataEntryPoint.from(context),
                CollaborationsDataEntryPoint.from(context)
            )
            ) {
                data.applyMode(SectionFilterData.MODE_MARK)
                data.applyQuickToggleEnabled(false)
                data.applyQuickToggleHiding(true)
            }

            val aiData = AiSListFilterDataEntryPoint.from(context)
            aiData.applyQuickToggleEnabled(false)
            aiData.applyQuickToggleHiding(true)
            for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
                aiData.setMarkMode(list, AiSListFilterData.MARK_MODE_OFF)
                aiData.setEverythingEnabled(list, false)
                for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                    aiData.setHideEnabled(list, section, false)
                }
            }

            OldVideosDataEntryPoint.from(context).applyQuickToggleEnabled(false)
            MediaServiceData.instance().setShortsQuickToggleEnabled(false)
            // The account's copy too (see HideContentData)
            val hideContentData = HideContentDataEntryPoint.from(context)
            hideContentData.applyWatchedQuickToggleEnabled(false)
            hideContentData.applyWatchedQuickToggleHiding(false)
            disableWatchedOptions()
            GeneralDataEntryPoint.from(context).isHideWatchedFromNotificationsEnabled = false
        }

        private fun disableWatchedOptions() {
            val context = getContext()

            HideContentDataEntryPoint.from(context).setContentHidden(MediaServiceData.CONTENT_WATCHED_ALL, false)
            ChannelGroupFilterDataEntryPoint.from(context).applyWatchedHidden(false)
            OpenedVideosDataEntryPoint.from(context).isHidden = false
        }

        private fun getPresenter(): QuickTogglePresenter = QuickTogglePresenterEntryPoint.from(getContext())

        private fun getContext(): Context = RuntimeEnvironment.getApplication()
    }
}
