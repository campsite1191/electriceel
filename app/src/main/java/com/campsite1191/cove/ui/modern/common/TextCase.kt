package com.campsite1191.cove.ui.modern.common

import java.util.Locale

/**
 * "LIVE" becomes "Live". Mixed case text ("Watch later", "iPhone") is kept as is.
 */
fun CharSequence?.sentenceCase(locale: Locale = Locale.getDefault()): String? {
    if (this == null) {
        return null
    }

    val value = toString()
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
