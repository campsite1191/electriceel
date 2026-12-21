package com.campsite1191.cove.media.googlecommon.common.api

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExp

internal class FileContent {
    @RegExp("[\\w\\W]*")
    private val mContent: String? = null

    val content: String?
        get() = mContent
}
