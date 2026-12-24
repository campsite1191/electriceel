package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class TopChannelsDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @Test
    fun shownByDefaultInEverySection() {
        val data = getData()

        assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.getMarkColor())
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(data.isEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
    }

    @Test
    fun savedApartFromShows() {
        val topChannels = getData()
        val shows = ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication())

        topChannels.setMode(SectionFilterData.MODE_HIDE)
        topChannels.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        shows.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)
        topChannels.setMarkColor(AiSListFilterData.MARK_COLOR_RED)

        assertEquals(SectionFilterData.MODE_HIDE, topChannels.getMode())
        assertEquals(SectionFilterData.MODE_HIDE, topChannels.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, topChannels.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, shows.getMode())
        assertEquals(SectionFilterData.MODE_MARK, shows.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_SHOW, shows.getMode(MediaGroup.TYPE_HOME))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, shows.getMarkColor())
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), TopChannelsData::class.java.simpleName)
        TestAccounts.clearSaved(getPrefs(), ShowsData::class.java.simpleName)
        getPrefs().onAccountChanged(null) // reads the cleared values again
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): TopChannelsData = TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
