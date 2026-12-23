package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ExploreTopicsDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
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
    fun savedApartFromTopChannels() {
        val exploreTopics = getData()
        val topChannels = TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication())

        exploreTopics.setMode(SectionFilterData.MODE_HIDE)
        exploreTopics.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        topChannels.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)
        exploreTopics.setMarkColor(AiSListFilterData.MARK_COLOR_RED)

        assertEquals(SectionFilterData.MODE_HIDE, exploreTopics.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, exploreTopics.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, topChannels.getMode())
        assertEquals(SectionFilterData.MODE_MARK, topChannels.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_SHOW, topChannels.getMode(MediaGroup.TYPE_HOME))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, topChannels.getMarkColor())
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), ExploreTopicsData::class.java.simpleName)
        TestAccounts.clearSaved(getPrefs(), TopChannelsData::class.java.simpleName)
        getPrefs().onAccountChanged(null) // reads the cleared values again
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): ExploreTopicsData = ExploreTopicsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
