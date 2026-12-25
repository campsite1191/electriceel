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
    fun emptyByDefault() {
        val data = dataProp

        assertTrue(data.isEmpty)
        assertFalse(data.isHidden("Anything at all"))
    }

    @Test
    fun keywordsAreSorted() {
        val data = dataProp

        data.addKeyword("unboxing")
        data.addKeyword("Asmr")
        data.addKeyword("tier list")

        assertEquals(listOf("asmr", "tier list", "unboxing"), data.keywords)
    }

    @Test
    fun keywordsSurviveRestart() {
        val data = dataProp

        data.addKeyword("reaction")
        data.addKeyword("Tier List")
        data.addKeyword("null") // a word, not a missing value
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(listOf("null", "reaction", "tier list"), restored.keywords)
        assertTrue(restored.isHidden("My tier list"))
        assertTrue(restored.isHidden("REACTION"))
    }

    @Test
    fun aListOfKeywordsIsAddedAndSaved() {
        val data = dataProp

        data.addKeyword("asmr")
        data.addKeywords(listOf("Prank", "asmr", "!!!", "tier list"))
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        val restored = dataProp

        assertEquals(listOf("asmr", "prank", "tier list"), restored.keywords)
        assertTrue(restored.isHidden("Best PRANK ever"))
        assertTrue(restored.isHidden("My tier list"))
    }

    @Test
    fun anEmptyListChangesNothing() {
        val data = dataProp

        data.addKeywords(listOf("!!!", ""))
        data.addKeywords(emptyList<String>())

        assertTrue(data.isEmpty)
    }

    @Test
    fun removingTheLastKeywordIsSaved() {
        val data = dataProp

        data.addKeyword("reaction")
        data.removeKeyword("reaction")
        prefsValue.onAccountChanged(null) // reads the saved values again: what the next start does

        assertTrue(dataProp.isEmpty)
    }

    @Test
    fun eachAccountHasItsOwnKeywords() {
        val prefs = prefsValue
        val data = dataProp

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.addKeyword("reaction")

        prefs.onAccountChanged(TestAccounts.SECOND)

        // Starts with no keywords, not the other account's
        assertTrue(data.keywords.isEmpty())

        data.addKeyword("prank")

        prefs.onAccountChanged(TestAccounts.FIRST)

        assertEquals(listOf("reaction"), data.keywords)
        assertFalse(data.isHidden("Best prank"))

        prefs.onAccountChanged(TestAccounts.SECOND)

        assertEquals(listOf("prank"), data.keywords)
        assertTrue(data.isHidden("Best prank"))
    }

    companion object {
        private const val DATA_KEY = "keyword_filter_data"

        private fun clearSaved() {
            TestAccounts.clearSaved(prefsValue, DATA_KEY)
            prefsValue.onAccountChanged(null) // reads the cleared values again
        }

        private val prefsValue: AppPrefs get() = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private val dataProp: KeywordFilterData get() = KeywordFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
