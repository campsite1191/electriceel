package com.campsite1191.cove.media.googlecommon.common.js

internal object JSInterpret {
    fun searchJson(
        startPattern: Regex,
        content: String,
        endPattern: Regex = Regex(";"),
        containsPattern: Regex = Regex("""\{(?s:.+?)\}""")
    ): String? {
        val jsonRegex = Regex("""(?:${startPattern.pattern})\s*(${containsPattern.pattern})\s*(?:${endPattern.pattern})""")
        val match = jsonRegex.find(content)

        if (match != null && match.groupValues.size == 2) {
            return match.groups[1]?.value
        }

        return null
    }
}
