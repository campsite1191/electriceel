package com.campsite1191.cove.media.googlecommon.common.api

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText

internal class FileContent {
    private var mContent: String? = null

    val content: String?
        get() = mContent

    internal fun applyRegExp(content: String): Boolean {
        mContent = RegExpText(content).firstOf("[\\w\\W]*")
        return mContent != null
    }
}
