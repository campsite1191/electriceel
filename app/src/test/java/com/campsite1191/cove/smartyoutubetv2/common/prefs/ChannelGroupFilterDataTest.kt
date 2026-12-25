package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ChannelGroupFilterDataTest {
    companion object {
        private val SUBSCRIPTIONS_ROW = ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW
        private val SUPPORTED_AREAS = intArrayOf(
            MediaGroup.TYPE_HOME, SUBSCRIPTIONS_ROW, MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_KIDS_HOME, MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_LIVE, MediaGroup.TYPE_GAMING, MediaGroup.TYPE_NEWS, MediaGroup.TYPE_MUSIC, MediaGroup.TYPE_SUBSCRIPTIONS
        )
    }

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
        prefsValue.onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun nothingIsHiddenByDefault() {
        val data = dataProp

        for (area in SUPPORTED_AREAS) {
            assertFalse(data.isHidden(area))
        }
    }

    @Test
    fun areasAreSetOneByOne() {
        val data = dataProp

        data.setHidden(MediaGroup.TYPE_HOME, true)
        data.setHidden(SUBSCRIPTIONS_ROW, true)
        data.setHidden(MediaGroup.TYPE_GAMING, true)
        data.setHidden(MediaGroup.TYPE_HOME, false)

        assertFalse(data.isHidden(MediaGroup.TYPE_HOME))
        assertTrue(data.isHidden(SUBSCRIPTIONS_ROW))
        assertTrue(data.isHidden(MediaGroup.TYPE_GAMING))
        assertFalse(data.isHidden(MediaGroup.TYPE_SUBSCRIPTIONS))
    }

    @Test
    fun everyAreaIsSupported() {
        val data = dataProp

        for (area in SUPPORTED_AREAS) {
            data.setHidden(area, true)

            assertTrue(data.isHidden(area))
        }
    }

    /**
     * The lists the user keeps, a channel page, search, Channels and a pinned item (a hash id) aren't areas
     */
    @Test
    fun otherSectionsAreNotAreas() {
        val data = dataProp
        val sections = intArrayOf(
            MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_WATCH_LATER, MediaGroup.TYPE_USER_PLAYLISTS, MediaGroup.TYPE_MY_VIDEOS,
            MediaGroup.TYPE_CHANNEL, MediaGroup.TYPE_SEARCH, MediaGroup.TYPE_CHANNEL_UPLOADS, "Pinned group".hashCode(), -1, 31
        )

        for (sectionId in sections) {
            data.setHidden(sectionId, true)

            assertFalse(data.isHidden(sectionId))
        }
    }

    @Test
    fun valuesSurviveRestart() {
        val data = dataProp

        data.setHidden(MediaGroup.TYPE_HOME, true)
        data.setHidden(SUBSCRIPTIONS_ROW, true)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertTrue(restored.isHidden(MediaGroup.TYPE_HOME))
        assertTrue(restored.isHidden(SUBSCRIPTIONS_ROW))
        assertFalse(restored.isHidden(MediaGroup.TYPE_GAMING))
    }

    /**
     * Subscriptions and the Subscriptions row added to Home would be left with nothing: they aren't areas of the subscribed channels
     */
    @Test
    fun subscribedChannelsHaveTheAreasOfTheGroupsButTheSubscriptions() {
        val data = dataProp

        for (area in SUPPORTED_AREAS) {
            data.setSubscribedHidden(area, true)
            val isSubscriptions = area == MediaGroup.TYPE_SUBSCRIPTIONS || area == SUBSCRIPTIONS_ROW

            assertEquals(!isSubscriptions, ChannelGroupFilterData.isSupportedSubscribedArea(area))
            assertEquals(!isSubscriptions, data.isSubscribedHidden(area))
        }

        assertFalse(ChannelGroupFilterData.isSupportedSubscribedArea(MediaGroup.TYPE_HISTORY))
    }

    /**
     * Saved apart from the areas of the groups, each with its own value
     */
    @Test
    fun subscribedAreasAreApartFromTheGroupsAndSurviveRestart() {
        val data = dataProp

        assertFalse(data.isSubscribedHidden(MediaGroup.TYPE_HOME))

        data.setSubscribedHidden(MediaGroup.TYPE_HOME, true)
        data.setSubscribedHidden(MediaGroup.TYPE_GAMING, true)
        data.setSubscribedHidden(MediaGroup.TYPE_GAMING, false)
        data.setHidden(MediaGroup.TYPE_NEWS, true)

        assertFalse(data.isHidden(MediaGroup.TYPE_HOME))
        assertFalse(data.isSubscribedHidden(MediaGroup.TYPE_NEWS))

        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertTrue(restored.isSubscribedHidden(MediaGroup.TYPE_HOME))
        assertFalse(restored.isSubscribedHidden(MediaGroup.TYPE_GAMING))
        assertTrue(restored.isHidden(MediaGroup.TYPE_NEWS))
        assertFalse(restored.isHidden(MediaGroup.TYPE_HOME))
        assertFalse(restored.isWatchedHidden())
    }

    @Test
    fun watchedVideosAreShownByDefault() {
        assertFalse(dataProp.isWatchedHidden())
    }

    /**
     * The areas were never set: they're saved as "null" and come back as none
     */
    @Test
    fun hidingWatchedVideosSurvivesRestartAndHidesNoArea() {
        val data = dataProp

        data.applyWatchedHidden(true)
        data.persistNow()
        ShadowLooper.shadowMainLooper().idle()
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertTrue(restored.isWatchedHidden())

        for (area in SUPPORTED_AREAS) {
            assertFalse(restored.isHidden(area))
        }

        restored.setHidden(MediaGroup.TYPE_GAMING, true)

        assertTrue(restored.isHidden(MediaGroup.TYPE_GAMING))
        assertFalse(restored.isHidden(MediaGroup.TYPE_HOME))
    }

    @Test
    fun eachAccountHasItsOwnValues() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.setHidden(MediaGroup.TYPE_HOME, true)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts from the defaults, not the other account's values
        assertFalse(data.isHidden(MediaGroup.TYPE_HOME))

        data.setHidden(MediaGroup.TYPE_GAMING, true)
        ShadowLooper.shadowMainLooper().idle()

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertTrue(data.isHidden(MediaGroup.TYPE_HOME))
        assertFalse(data.isHidden(MediaGroup.TYPE_GAMING))

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertFalse(data.isHidden(MediaGroup.TYPE_HOME))
        assertTrue(data.isHidden(MediaGroup.TYPE_GAMING))
    }

    private fun clearSaved() {
        TestAccounts.clearSaved(prefsValue, ChannelGroupFilterData::class.java.simpleName)
    }

    private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

    private val dataProp: ChannelGroupFilterData get() = ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
