package com.campsite1191.cove.util

import android.graphics.Typeface
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A search field with the keyboard's corrections off
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class TypingCorrectionTest {
    private lateinit var field: EditText

    /**
     * As the search fields' layouts have them: plain text, in a font of their own (the Modern search's is bold)
     */
    @Before
    fun setUp() {
        field = EditText(RuntimeEnvironment.getApplication())
        field.inputType = InputType.TYPE_CLASS_TEXT
        field.typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    /**
     * What the keyboard is told when it opens, on every device: text that filters a list, without suggestions. Not a
     * password, so the keyboard keeps its mic.
     */
    @Test
    fun theKeyboardIsToldAFilterWithoutSuggestions() {
        TypingCorrection.turnOff(field)

        val editorInfo = EditorInfo()
        field.onCreateInputConnection(editorInfo)

        assertEquals(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_FILTER or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            editorInfo.inputType
        )
    }

    /**
     * Only what the keyboard is told changes, not the field's font
     */
    @Test
    fun theFieldKeepsItsFont() {
        val font = field.typeface

        TypingCorrection.turnOff(field)

        assertSame(font, field.typeface)
    }
}
