package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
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
class ShowsDataTest {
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
        assertFalse(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
    }

    /**
     * Its own default doesn't change the one of the other filters
     */
    @Test
    fun otherFiltersStillMarkByDefault() {
        dataProp

        assertEquals(SectionFilterData.MODE_MARK, WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication()).mode)
    }

    @Test
    fun savedApartFromWatchLater() {
        val shows = dataProp
        val watchLater = WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication())

        shows.applyMode(SectionFilterData.MODE_HIDE)
        shows.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        shows.applyMarkColor(AiSListFilterData.MARK_COLOR_RED)
        watchLater.applyMode(SectionFilterData.MODE_MARK)

        assertEquals(SectionFilterData.MODE_HIDE, shows.mode)
        assertEquals(SectionFilterData.MODE_MARK, watchLater.mode)
        assertEquals(SectionFilterData.MODE_SHOW, shows.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, watchLater.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, watchLater.markColor)
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, ShowsData::class.java.simpleName)
        TestAccounts.clearSaved(prefsValue, WatchLaterData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the cleared values again
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: ShowsData get() = ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
