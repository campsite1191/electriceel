package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.CategoryFilterDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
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
class CategoryFilterDataTest {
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
    fun shownByDefaultInHomeOnly() {
        for (data in all()) {
            assertEquals(SectionFilterData.MODE_SHOW, data.getMode())
            assertEquals(AiSListFilterData.MARK_COLOR_OFF, data.getMarkColor())
            assertEquals(SectionFilterData.MODE_SHOW, data.getMode(MediaGroup.TYPE_HOME))
            assertFalse(data.isEnabled(MediaGroup.TYPE_HOME))

            // The categories are looked up in Home alone
            data.setMode(SectionFilterData.MODE_MARK)
            assertTrue(data.isMarkingEnabled(MediaGroup.TYPE_HOME))

            for (sectionId in intArrayOf(
                MediaGroup.TYPE_SUBSCRIPTIONS,
                MediaGroup.TYPE_HISTORY,
                MediaGroup.TYPE_GAMING,
                MediaGroup.TYPE_MUSIC,
                MediaGroup.TYPE_SEARCH,
                MediaGroup.TYPE_CHANNEL,
                SectionFilterData.SECTION_CHANNEL_GROUPS
            )) {
                assertFalse(data.isFilteredSection(sectionId))
                assertFalse(data.isEnabled(sectionId))
            }
        }
    }

    @Test
    fun inTheOrderOfTheSettingsWithTheirLabels() {
        val categories = all()
        val titles = intArrayOf(
            R.string.categories_music,
            R.string.categories_gaming,
            R.string.categories_sports,
            R.string.categories_news,
            R.string.categories_tech
        )
        // The title, unless it's too long for a card
        val labels = intArrayOf(
            R.string.categories_music,
            R.string.categories_gaming,
            R.string.categories_sports,
            R.string.news_label,
            R.string.tech_label
        )

        assertEquals(5, categories.size)

        for (i in categories.indices) {
            assertEquals(titles[i], categories[i].getTitleResId())
            assertEquals(labels[i], categories[i].getLabelResId())
            // The same instances each time
            assertSame(categories[i], all()[i])
        }
    }

    /**
     * A category checked in Hide content before it could be marked stays hidden until a mode is picked
     */
    @Test
    fun hiddenWhileTheReplacedOptionIsChecked() {
        val hideContent = HideContentDataEntryPoint.from(RuntimeEnvironment.getApplication())
        hideContent.setContentHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        hideContent.setContentHidden(MediaServiceData.CONTENT_TECH_HOME, true)
        val media = MediaServiceData.instance()
        val categories = all()

        assertEquals(SectionFilterData.MODE_SHOW, categories[0].getMode())
        assertEquals(SectionFilterData.MODE_HIDE, categories[1].getMode())
        assertTrue(categories[1].isHidingEnabled(MediaGroup.TYPE_HOME))
        assertEquals(SectionFilterData.MODE_SHOW, categories[2].getMode())
        assertEquals(SectionFilterData.MODE_SHOW, categories[3].getMode())
        assertEquals(SectionFilterData.MODE_HIDE, categories[4].getMode())

        // A color picked first keeps the mode and the option
        categories[1].setMarkColor(AiSListFilterData.MARK_COLOR_RED)
        assertEquals(SectionFilterData.MODE_HIDE, categories[1].getMode())
        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_GAMING_HOME))

        // The picked mode wins, and unchecks the option it replaces, that one only
        categories[1].setMode(SectionFilterData.MODE_MARK)
        assertEquals(SectionFilterData.MODE_MARK, categories[1].getMode())
        assertFalse(media.isContentHiddenInSettings(MediaServiceData.CONTENT_GAMING_HOME))
        assertTrue(media.isContentHiddenInSettings(MediaServiceData.CONTENT_TECH_HOME))
        assertEquals(SectionFilterData.MODE_HIDE, categories[4].getMode())

        categories[4].setMode(SectionFilterData.MODE_SHOW)
        assertEquals(SectionFilterData.MODE_SHOW, categories[4].getMode())
        assertFalse(media.isContentHiddenInSettings(MediaServiceData.CONTENT_TECH_HOME))

        // Kept after a restart
        restart()
        assertEquals(SectionFilterData.MODE_MARK, all()[1].getMode())
        assertEquals(SectionFilterData.MODE_SHOW, all()[4].getMode())
    }

    @Test
    fun eachAccountKeepsItsReplacedOption() {
        val prefs = getPrefs()

        prefs.onAccountChanged(TestAccounts.FIRST)
        HideContentDataEntryPoint.from(RuntimeEnvironment.getApplication()).setContentHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes
        prefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_SHOW, getMusic().getMode())

        getMusic().setMode(SectionFilterData.MODE_MARK)
        ShadowLooper.shadowMainLooper().idle() // saved before the account changes
        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals(SectionFilterData.MODE_HIDE, getMusic().getMode())

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(SectionFilterData.MODE_MARK, getMusic().getMode())
    }

    @Test
    fun eachCategoryIsSavedApart() {
        var categories = all()

        categories[0].setMode(SectionFilterData.MODE_HIDE)
        categories[2].setMode(SectionFilterData.MODE_MARK)
        categories[2].setMarkColor(AiSListFilterData.MARK_COLOR_BLUE)
        restart()
        categories = all()

        assertEquals(SectionFilterData.MODE_HIDE, categories[0].getMode())
        assertEquals(SectionFilterData.MODE_SHOW, categories[1].getMode())
        assertEquals(SectionFilterData.MODE_MARK, categories[2].getMode())
        assertEquals(AiSListFilterData.MARK_COLOR_BLUE, categories[2].getMarkColor())
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, categories[3].getMarkColor())
        assertEquals(SectionFilterData.MODE_SHOW, categories[4].getMode())
    }

    private companion object {
        private val KEYS = arrayOf(
            CategoryFilterData.MUSIC_KEY,
            CategoryFilterData.GAMING_KEY,
            CategoryFilterData.SPORTS_KEY,
            CategoryFilterData.NEWS_KEY,
            CategoryFilterData.TECH_KEY
        )

        /**
         * AppPrefs outlives the test, so do the saved values. So does MediaServiceData, which doesn't read its saved values in the tests.
         */
        private fun clearSaved() {
            for (key in KEYS) {
                TestAccounts.clearSaved(getPrefs(), key)
            }

            TestAccounts.clearSaved(getPrefs(), HideContentData.HIDE_CONTENT_DATA)
            getPrefs().onAccountChanged(null) // reads the cleared values again
            MediaServiceData.instance().setHiddenContentInSettings(MediaServiceData.CONTENT_HIDDEN_DEFAULT)
        }

        /**
         * The saved values are read again
         */
        private fun restart() {
            for (data in all()) {
                data.persistNow()
            }

            ShadowLooper.shadowMainLooper().idle()
            getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun all(): Array<CategoryFilterData> = CategoryFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getMusic(): CategoryFilterData = all()[0]
    }
}
