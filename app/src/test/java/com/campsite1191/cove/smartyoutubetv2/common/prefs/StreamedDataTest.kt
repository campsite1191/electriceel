package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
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
import org.robolectric.shadows.ShadowLooper

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class StreamedDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        prefs.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        prefs.onAccountChanged(null) // the anonymous account
        clearSaved()
    }

    @Test
    fun markedInPurpleByDefaultInEverySection() {
        assertEquals(SectionFilterData.MODE_MARK, data.getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_PURPLE, data.getMarkColor())
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertEquals(SectionFilterData.MODE_MARK, data.getMode(MediaGroup.TYPE_SEARCH))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
    }

    /**
     * The Live section, where every video is a stream, isn't one of the setting's sections
     */
    @Test
    fun liveSectionIsntFiltered() {
        data.setMode(SectionFilterData.MODE_HIDE)
        data.setMode(MediaGroup.TYPE_LIVE, SectionFilterData.MODE_HIDE)

        assertFalse(data.isFilteredSection(MediaGroup.TYPE_LIVE))
        assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_LIVE))
        assertFalse(data.isEnabled(MediaGroup.TYPE_LIVE))
        assertTrue(data.isFilteredSection(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun savedApartFromShows() {
        val streamed = data
        val shows = ShowsDataEntryPoint.from(RuntimeEnvironment.getApplication())

        streamed.setMode(SectionFilterData.MODE_HIDE)
        streamed.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        streamed.setMarkColor(AiSListFilterData.MARK_COLOR_RED)

        assertEquals(SectionFilterData.MODE_HIDE, streamed.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, streamed.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_SHOW, shows.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, shows.getMode(MediaGroup.TYPE_HOME))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, shows.getMarkColor())
    }

    /**
     * A picked color wins over the purple default after a restart
     */
    @Test
    fun colorSurvivesRestart() {
        data.setMarkColor(AiSListFilterData.MARK_COLOR_BLUE)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(null) // reads the saved values again: what the next start does

        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, data.getMarkColor())
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(prefs, StreamedData::class.java.simpleName)
        TestAccounts.clearSaved(prefs, ShowsData::class.java.simpleName)
        prefs.onAccountChanged(null) // reads the cleared values again
    }

    private val prefs: AppPrefs
        get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val data: StreamedData
        get() = StreamedDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
