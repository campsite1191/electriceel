package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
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
class WatchLaterDataTest {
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
    fun markedByDefaultInEverySection() {
        val data = dataProp

        assertEquals(SectionFilterData.MODE_MARK, data.mode)
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, data.markColor)
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_GAMING))
        assertFalse(data.isHidingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HISTORY))
    }

    @Test
    fun savedApartFromCollaborations() {
        val watchLater = dataProp
        val collaborations = CollaborationsDataEntryPoint.from(RuntimeEnvironment.getApplication())

        watchLater.applyMode(SectionFilterData.MODE_HIDE)
        watchLater.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
        watchLater.applyMarkColor(AiSListFilterData.MARK_COLOR_RED)
        collaborations.applyMode(SectionFilterData.MODE_MARK)

        assertEquals(SectionFilterData.MODE_HIDE, watchLater.mode)
        assertEquals(SectionFilterData.MODE_MARK, collaborations.mode)
        assertEquals(SectionFilterData.MODE_SHOW, watchLater.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, collaborations.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(AiSListFilterData.MARK_COLOR_GREEN, collaborations.markColor)
    }

    @Test
    fun valuesSurviveRestart() {
        val data = dataProp

        data.applyMode(SectionFilterData.MODE_MARK)
        data.setMode(MediaGroup.TYPE_HOME, SectionFilterData.MODE_SHOW)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_HIDE)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(SectionFilterData.MODE_HIDE, restored.mode)
        assertEquals(SectionFilterData.MODE_SHOW, restored.getMode(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, restored.getMode(MediaGroup.TYPE_GAMING))
        assertEquals(SectionFilterData.MODE_MARK, restored.getMode(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, WatchLaterData::class.java.simpleName)
        TestAccounts.clearSaved(prefsValue, CollaborationsData::class.java.simpleName)
        prefsValue.onAccountChanged(null) // reads the cleared values again
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: WatchLaterData get() = WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
