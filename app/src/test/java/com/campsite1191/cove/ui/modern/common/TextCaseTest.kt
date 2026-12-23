package com.campsite1191.cove.ui.modern.common

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextCaseTest {
    @Test
    fun allCaps_becomesSentenceCase() {
        assertEquals("Live", "LIVE".sentenceCase(Locale.ENGLISH))
        assertEquals("Spazio", "SPAZIO".sentenceCase(Locale.ITALIAN))
        assertEquals("Top 20 music", "TOP 20 MUSIC".sentenceCase(Locale.ENGLISH))
    }

    @Test
    fun mixedCase_isKept() {
        assertEquals("Watch later", "Watch later".sentenceCase(Locale.ENGLISH))
        assertEquals("iPhone", "iPhone".sentenceCase(Locale.ENGLISH))
        assertEquals("Home", "Home".sentenceCase(Locale.ENGLISH))
    }

    @Test
    fun shortOrEmpty_isKept() {
        assertEquals("A", "A".sentenceCase(Locale.ENGLISH))
        assertEquals("4K", "4K".sentenceCase(Locale.ENGLISH))
        assertEquals("", "".sentenceCase(Locale.ENGLISH))
        val none: CharSequence? = null
        assertNull(none.sentenceCase(Locale.ENGLISH))
    }
}
