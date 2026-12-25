package com.campsite1191.cove.media.googlecommon.common.api

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText

internal class FileContent {
    private var sourceContent: String? = null

    val content: String?
        get() = sourceContent

    internal fun applyRegExp(content: String): Boolean {
        sourceContent = RegExpText(content).firstOf("[\\w\\W]*")
        return sourceContent != null
    }
}
