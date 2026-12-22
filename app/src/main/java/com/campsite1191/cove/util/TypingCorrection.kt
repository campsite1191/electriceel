package com.campsite1191.cove.util

import android.text.InputType
import android.widget.EditText
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.SearchDataEntryPoint

/**
 * The keyboard's corrections and suggestions while a search is typed: off by default (Settings, Search), in every search field
 * alike — the search screen, the channel search, the channels filter and the settings search
 */
class TypingCorrection private constructor() {
    companion object {
        /**
         * Text that filters a list, without suggestions: the keyboard doesn't correct words, and keeps its mic for voice typing.<br></br>
         * Gboard for Android TV (16.1, on a Shield) ignores textNoSuggestions alone: it corrected "teh" to "the" on the space. It
         * doesn't correct in a filter, and shows the mic there (it shows suggestions as the text is typed, applying none). Not a
         * visible password: no keyboard corrects in one either, but they drop the mic in a password field.
         */
        @VisibleForTesting
        @JvmField
        val OFF_INPUT_TYPE: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_FILTER or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

        /**
         * Turns the keyboard's corrections off in a search field, unless the search setting keeps them
         */
        @JvmStatic
        fun applySearchSetting(field: EditText) {
            if (SearchDataEntryPoint.from(field.context).isTypingCorrectionDisabled) {
                turnOff(field)
            }
        }

        /**
         * Before the field has the keyboard: the keyboard reads the type when it opens. Only what the keyboard is told changes.
         */
        @JvmStatic
        fun turnOff(field: EditText) {
            field.setRawInputType(OFF_INPUT_TYPE)
        }
    }
}
