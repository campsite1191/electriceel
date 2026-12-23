package com.campsite1191.cove.media.youtubeapi.app.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText

/**
 * Data contained inside m=base js file (modern clients) or m=main js file (Cobalt/Legacy)<br></br>
 * NOTE: Same pattern can be encountered 3 times or more<br></br>
 * We should use the first one because other ones contain wrong client id.
 */
open class ClientData {
    /**
     *  We need first occurrence of the pattern (Android TV device).<br></br>
     *  NOTE: old patterns (if match found) contain wrong client id (Http 401 error).
     */
    private var mClientId: String? = null

    /**
     *  We need first occurrence of the pattern (Android TV device).<br></br>
     *  NOTE: old patterns (if match found) contain wrong client id (Http 401 error).
     */
    private var mClientSecret: String? = null

    open fun getClientId(): String? = mClientId

    open fun getClientSecret(): String? = mClientSecret

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        mClientId = values.firstOf("clientId:\"([-\\w]+\\.apps\\.googleusercontent\\.com)\",\\n?[$\\w]+:\"\\w+\"")
        mClientSecret = values.firstOf("clientId:\"[-\\w]+\\.apps\\.googleusercontent\\.com\",\\n?[$\\w]+:\"(\\w+)\"")
        return listOf(mClientId, mClientSecret).any { it != null }
    }
}
