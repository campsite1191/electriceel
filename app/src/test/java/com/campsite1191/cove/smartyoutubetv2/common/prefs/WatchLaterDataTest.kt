package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * The shared behavior of SectionFilterData is covered by CollaborationsDataTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class WatchLaterDataTest {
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
    fun markedByDefaultInEverySection() {
        val data = getData()

        assertEquals(SectionFilterData.MODE_MARK, data.getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, data.getMarkColor())
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_GAMING))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun savedApartFromCollaborations() {
        val watchLater = getData()
        val collaborations = CollaborationsDataEntryPoint.from(RuntimeEnvironment.getApplication())

        watchLater.setMode(SectionFilterData.MODE_HIDE)
        watchLater.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        watchLater.setMarkColor(AiSListFilterData.MARK_COLOR_RED)
        collaborations.setMode(SectionFilterData.MODE_MARK)

        assertEquals(SectionFilterData.MODE_HIDE, watchLater.getMode())
        assertEquals(SectionFilterData.MODE_MARK, collaborations.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, watchLater.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, collaborations.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, collaborations.getMarkColor())
    }

    @Test
    fun valuesSurviveRestart() {
        val data = getData()

        data.setMode(SectionFilterData.MODE_MARK)
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_HIDE)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode())
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), WatchLaterData::class.java.simpleName)
        TestAccounts.clearSaved(getPrefs(), CollaborationsData::class.java.simpleName)
        getPrefs().onAccountChanged(null) // reads the cleared values again
    }

    private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private fun getData(): WatchLaterData = WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
