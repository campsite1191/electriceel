package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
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
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ExploreTopicsDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefsValue.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefsValue.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @Test
    fun shownByDefaultInEverySection() {
        val data = dataProp

        assertEquals(SectionFilterData.MODE_SHOW, data.mode)
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.markColor)
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(data.isEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
    }

    @Test
    fun savedApartFromTopChannels() {
        val exploreTopics = dataProp
        val topChannels = TopChannelsDataEntryPoint.from(RuntimeEnvironment.getApplication())

        exploreTopics.applyMode(SectionFilterData.MODE_HIDE)
        exploreTopics.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        topChannels.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_MARK)
        exploreTopics.applyMarkColor(AiSListFilterData.MARK_COLOR_RED)

        assertEquals(SectionFilterData.MODE_HIDE, exploreTopics.mode)
        assertEquals(SectionFilterData.MODE_SHOW, exploreTopics.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, topChannels.mode)
        assertEquals(SectionFilterData.MODE_MARK, topChannels.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_SHOW, topChannels.getMode(MediaGroup.TYPE_HOME))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, topChannels.markColor)
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, ExploreTopicsData::class.java.simpleName)
        TestAccounts.clearSaved(prefsValue, TopChannelsData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the cleared values again
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: ExploreTopicsData get() = ExploreTopicsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
