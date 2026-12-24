package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.KeywordFilterDataEntryPoint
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class KeywordFilterDataTest {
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
        getPrefs().onAccountChanged(null)
        clearSaved()
    }

    @Test
    fun emptyByDefault() {
        val data = getData()

        assertTrue(data.isEmpty)
        assertFalse(data.isHidden("Anything at all"))
    }

    @Test
    fun keywordsAreSorted() {
        val data = getData()

        data.addKeyword("unboxing")
        data.addKeyword("Asmr")
        data.addKeyword("tier list")

        assertEquals(listOf("asmr", "tier list", "unboxing"), data.getKeywords())
    }

    @Test
    fun keywordsSurviveRestart() {
        val data = getData()

        data.addKeyword("reaction")
        data.addKeyword("Tier List")
        data.addKeyword("null") // a word, not a missing value
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(listOf("null", "reaction", "tier list"), restored.getKeywords())
        assertTrue(restored.isHidden("My tier list"))
        assertTrue(restored.isHidden("REACTION"))
    }

    @Test
    fun aListOfKeywordsIsAddedAndSaved() {
        val data = getData()

        data.addKeyword("asmr")
        data.addKeywords(listOf("Prank", "asmr", "!!!", "tier list"))
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = getData()

        assertEquals(listOf("asmr", "prank", "tier list"), restored.getKeywords())
        assertTrue(restored.isHidden("Best PRANK ever"))
        assertTrue(restored.isHidden("My tier list"))
    }

    @Test
    fun anEmptyListChangesNothing() {
        val data = getData()

        data.addKeywords(listOf("!!!", ""))
        data.addKeywords(emptyList<String>())

        assertTrue(data.isEmpty)
    }

    @Test
    fun removingTheLastKeywordIsSaved() {
        val data = getData()

        data.addKeyword("reaction")
        data.removeKeyword("reaction")
        getPrefs().onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(getData().isEmpty)
    }

    @Test
    fun eachAccountHasItsOwnKeywords() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.addKeyword("reaction")

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts with no keywords, not the other account's
        assertTrue(data.getKeywords().isEmpty())

        data.addKeyword("prank")

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals(listOf("reaction"), data.getKeywords())
        assertFalse(data.isHidden("Best prank"))

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(listOf("prank"), data.getKeywords())
        assertTrue(data.isHidden("Best prank"))
    }

    companion object {
        private const val DATA_KEY = "keyword_filter_data"

        private fun clearSaved() {
            TestAccounts.clearSaved(getPrefs(), DATA_KEY)
            getPrefs().onAccountChanged(null) // reads the cleared values again
        }

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): KeywordFilterData = KeywordFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
