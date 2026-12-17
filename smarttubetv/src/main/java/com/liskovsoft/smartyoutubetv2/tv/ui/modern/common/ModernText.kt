package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import java.util.Locale

/**
 * Text conventions of the modern interface: labels in sentence case, never all caps.
 */
object ModernText {
    /**
     * "LIVE" becomes "Live". Mixed case text ("Watch later", "iPhone") is kept as is.
     */
    @JvmStatic
    fun sentenceCase(text: CharSequence?): String? = sentenceCase(text, Locale.getDefault())

    @JvmStatic
    fun sentenceCase(text: CharSequence?, locale: Locale): String? {
        if (text == null) {
            return null
        }

        val value = text.toString()
        var letters = 0

        for (c in value) {
            if (Character.isLetter(c)) {
                if (Character.isLowerCase(c)) {
                    return value
                }
                letters++
            }
        }

        if (letters < 2) {
            return value
        }

        val lower = value.lowercase(locale)

        for (i in lower.indices) {
            if (Character.isLetter(lower[i])) {
                return lower.substring(0, i) + lower.substring(i, i + 1).uppercase(locale) + lower.substring(i + 1)
            }
        }

        return lower
    }
}
