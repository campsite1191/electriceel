package com.campsite1191.cove.media.googlecommon.common.converters.regexp

import java.util.regex.Pattern

/**
 * Extracts string values from a plain-text response using ordered regular expressions.
 * Mirrors the old reflective parser: the first pattern that finds a non-null group wins,
 * and capture group 1 is used when present, otherwise the whole match.
 */
internal class RegExpText(private val content: String) {
    fun firstOf(vararg patterns: String): String? {
        for (pattern in patterns) {
            val matcher = Pattern.compile(pattern).matcher(content)
            if (!matcher.find()) {
                continue
            }

            val value = if (matcher.groupCount() >= 1) matcher.group(1) else matcher.group(0)
            if (value != null) {
                return value
            }
        }

        return null
    }
}
