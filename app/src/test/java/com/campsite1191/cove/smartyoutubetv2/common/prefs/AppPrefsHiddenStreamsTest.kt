package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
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
import java.util.Collections

/**
 * Hide streams from Subscriptions of Hide content is part of Streamed or Live now (see AppPrefs.migrateHiddenStreams)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AppPrefsHiddenStreamsTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        clearSaved()
        // As at the start: they read the account's settings again when it changes
        HideContentDataEntryPoint.from(RuntimeEnvironment.getApplication())
        getStreamed()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun checkedOptionHidesStreamsInSubscriptionsOnly() {
        saveHiddenContent(TestAccounts.FIRST.name!!, HIDDEN)

        getPrefs().onAccountChanged(TestAccounts.FIRST)

        val streamed = getStreamed()
        assertEquals(SectionFilterData.MODE_HIDE, streamed.getMode())
        assertTrue(streamed.isHidingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(streamed.isEnabled(MediaGroup.TYPE_HOME))
        assertFalse(streamed.isEnabled(MediaGroup.TYPE_HISTORY))
        // The option is gone, the rest of the hidden content stays
        assertFalse(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS))
        assertTrue(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))
        assertEquals(MediaServiceData.CONTENT_MIXES, getSavedHiddenContent(TestAccounts.FIRST.name!!))
    }

    @Test
    fun pickedModeStaysAsItWasSet() {
        saveHiddenContent(TestAccounts.FIRST.name!!, HIDDEN)
        getPrefs().setData(TestAccounts.FIRST.name + "_" + STREAMED_KEY, Helpers.mergeData(SectionFilterData.MODE_MARK))

        getPrefs().onAccountChanged(TestAccounts.FIRST)

        val streamed = getStreamed()
        assertEquals(SectionFilterData.MODE_MARK, streamed.getMode())
        assertTrue(streamed.isMarkingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertTrue(streamed.isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertFalse(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS))
    }

    @Test
    fun eachAccountWhenItsSelected() {
        saveHiddenContent(TestAccounts.FIRST.name!!, HIDDEN)

        getPrefs().onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_MARK, getStreamed().getMode())
        assertEquals(HIDDEN, getSavedHiddenContent(TestAccounts.FIRST.name!!))

        getPrefs().onAccountChanged(TestAccounts.FIRST)

        assertEquals(SectionFilterData.MODE_HIDE, getStreamed().getMode())

        getPrefs().onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_MARK, getStreamed().getMode())
    }

    /**
     * E.g. from a device with a version before the option moved
     */
    @Test
    fun syncedOptionMovesToo() {
        getPrefs().onAccountChanged(TestAccounts.FIRST)
        assertEquals(SectionFilterData.MODE_MARK, getStreamed().getMode())

        saveHiddenContent(TestAccounts.FIRST.name!!, HIDDEN)
        getPrefs().onProfileDataSynced(Collections.singleton(HideContentData.HIDE_CONTENT_DATA))

        assertTrue(getStreamed().isHidingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(getStreamed().isEnabled(MediaGroup.TYPE_HOME))
        assertFalse(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS))
        assertTrue(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))
    }

    @Test
    fun copiedOptionMovesToo() {
        saveHiddenContent(TestAccounts.FIRST.name!!, HIDDEN)
        getPrefs().onAccountChanged(TestAccounts.SECOND)

        getPrefs().copyProfileData(TestAccounts.FIRST)

        assertTrue(getStreamed().isHidingEnabled(MediaGroup.TYPE_SUBSCRIPTIONS))
        assertFalse(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS))
        assertEquals(MediaServiceData.CONTENT_MIXES, getSavedHiddenContent(TestAccounts.SECOND.name!!))
    }

    @Test
    fun nothingChangesWithoutTheOption() {
        saveHiddenContent(TestAccounts.FIRST.name!!, MediaServiceData.CONTENT_MIXES)

        getPrefs().onAccountChanged(TestAccounts.FIRST)
        ShadowLooper.shadowMainLooper().idle()

        assertEquals(SectionFilterData.MODE_MARK, getStreamed().getMode())
        assertTrue(getStreamed().isMarkingEnabled(MediaGroup.TYPE_HOME))
        assertTrue(getMedia().isContentHiddenInSettings(MediaServiceData.CONTENT_MIXES))
        assertEquals("", getPrefs().getData(TestAccounts.FIRST.name + "_" + STREAMED_KEY))
    }

    private fun saveHiddenContent(profileName: String, hiddenContent: Int) {
        getPrefs().setData(profileName + "_" + HideContentData.HIDE_CONTENT_DATA, Helpers.mergeData(hiddenContent, false, false))
    }

    private fun getSavedHiddenContent(profileName: String): Int {
        return Helpers.parseInt(Helpers.splitData(getPrefs().getData(profileName + "_" + HideContentData.HIDE_CONTENT_DATA)), 0, -1)
    }

    /**
     * AppPrefs outlives the test, so do the saved values. So does MediaServiceData, which doesn't read its saved values in the tests.
     */
    private fun clearSaved() {
        TestAccounts.clearSaved(getPrefs(), HideContentData.HIDE_CONTENT_DATA)
        TestAccounts.clearSaved(getPrefs(), STREAMED_KEY)
        getPrefs().onAccountChanged(null) // reads the cleared values again
        getMedia().setHiddenContentInSettings(MediaServiceData.CONTENT_HIDDEN_DEFAULT)
    }

    private fun getPrefs(): AppPrefs {
        return AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    private fun getStreamed(): StreamedData {
        return StreamedDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    private fun getMedia(): MediaServiceData {
        return MediaServiceData.instance()
    }

    private companion object {
        private val STREAMED_KEY = StreamedData::class.java.simpleName
        private val HIDDEN = MediaServiceData.CONTENT_MIXES or MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS
    }
}
