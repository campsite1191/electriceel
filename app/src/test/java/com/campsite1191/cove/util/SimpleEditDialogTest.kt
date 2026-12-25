package com.campsite1191.cove.util

import android.widget.EditText
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * An IPv4 address's field: the keyboard's number pad, and an address typed on it whole. A pasted text in one line.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SimpleEditDialogTest {
    private lateinit var mField: EditText

    @Before
    fun setUp() {
        mField = EditText(RuntimeEnvironment.getApplication())
        SimpleEditDialog.setCharacters(mField, SimpleEditDialog.IPV4_CHARACTERS, SimpleEditDialog.IPV4_INPUT_TYPE)
    }

    /**
     * What the keyboard is told: its number pad, with the dot
     */
    @Test
    fun theKeyboardIsTheNumberPad() {
        assertEquals(SimpleEditDialog.IPV4_INPUT_TYPE, mField.inputType)
    }

    /**
     * The number pad's own filter takes one dot: 192.0.2.1 would end as 192.021
     */
    @Test
    fun anAddressKeepsEachOfItsDots() {
        typeKeys("192.0.2.1")

        assertEquals("192.0.2.1", mField.text.toString())
    }

    /**
     * Pasted or typed, what isn't in an IPv4 address is left out
     */
    @Test
    fun lettersAndColonsAreLeftOut() {
        mField.text.append("dns 1.1.1.1: a,b")

        assertEquals("1.1.1.1", mField.text.toString())
    }

    /**
     * A pasted text is one line, as the fields are
     */
    @Test
    fun aPastedTextIsOneLine() {
        assertEquals("http://host:8080/path", SimpleEditDialog.toOneLine(" http://host:8080/path \n", SimpleEditDialog.LINE_SEPARATOR))
        assertEquals("a b c", SimpleEditDialog.toOneLine("a\r\n  b\n\n c", SimpleEditDialog.LINE_SEPARATOR))
        assertEquals("", SimpleEditDialog.toOneLine(" \n ", SimpleEditDialog.LINE_SEPARATOR))
        assertEquals("", SimpleEditDialog.toOneLine(null, SimpleEditDialog.LINE_SEPARATOR))
    }

    /**
     * In a list's field each line of a pasted list stays an item, the blank ones left out
     */
    @Test
    fun aPastedListKeepsItsLinesAsItems() {
        assertEquals(
            "Keyword 1, Keyword xyz 2, abc 3",
            SimpleEditDialog.toOneLine("\nKeyword 1\nKeyword xyz 2\r\n\n  abc 3\n", SimpleEditDialog.LIST_LINE_SEPARATOR)
        )
    }

    /**
     * As a keyboard commits them: one at a time, each through the field's filters
     */
    private fun typeKeys(keys: String) {
        for (key in keys.toCharArray()) {
            mField.text.insert(mField.text.length, key.toString())
        }
    }
}
