package com.campsite1191.cove.browse.ui.keywords

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordWordsUiStateTest {
    private fun words(): Map<String, List<String>> = linkedMapOf(
        "A" to listOf("apple", "ant"),
        "B" to listOf("bee")
    )

    @Test
    fun update_groupsWordsUnderTheirLettersAndSelectsTheFirst() {
        val state = KeywordWordsUiState().update("Words of the feed", "1,234 words", words()) { it == "ant" }

        assertEquals("Words of the feed", state.title)
        assertEquals("1,234 words", state.description)
        assertEquals(listOf("A", "B"), state.letters)
        assertEquals(listOf("apple", "ant"), state.words)
        assertEquals(0, state.selectedLetter)
        assertEquals(setOf("ant"), state.checkedWords)
        assertEquals(1L, state.focusGeneration)
    }

    @Test
    fun update_againTakesTheFocusBackToTheFirstLetter() {
        val first = KeywordWordsUiState().update("Title", "Description", words()) { false }
        val second = first.selectLetter(1).update("Title", "Description", words()) { true }

        assertEquals(0, second.selectedLetter)
        assertEquals(2L, second.focusGeneration)
        assertEquals(setOf("apple", "ant", "bee"), second.checkedWords)
    }

    @Test
    fun selectLetter_showsItsWords() {
        val state = KeywordWordsUiState().update("Title", "Description", words()) { false }

        val second = state.selectLetter(1)
        assertEquals(1, second.selectedLetter)
        assertEquals(listOf("bee"), second.words)
    }

    @Test
    fun selectLetter_outOfRangeOrShownAlready_keepsTheState() {
        val state = KeywordWordsUiState().update("Title", "Description", words()) { false }

        assertEquals(state, state.selectLetter(-1))
        assertEquals(state, state.selectLetter(2))
        assertEquals(state, state.selectLetter(0))
    }

    @Test
    fun setChecked_addsAndRemovesTheWord() {
        val state = KeywordWordsUiState().update("Title", "Description", words()) { false }

        val checked = state.setChecked("bee", true)
        assertEquals(setOf("bee"), checked.checkedWords)

        val unchecked = checked.setChecked("bee", false)
        assertTrue(unchecked.checkedWords.isEmpty())
    }

    @Test
    fun update_withoutWords_leavesAnEmptyScreen() {
        val state = KeywordWordsUiState().update("Title", "Description", emptyMap()) { true }

        assertTrue(state.letters.isEmpty())
        assertTrue(state.words.isEmpty())
        assertTrue(state.checkedWords.isEmpty())
        assertEquals(1L, state.focusGeneration)
    }
}
