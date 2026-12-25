package com.campsite1191.cove.media.youtubeapi.app.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText

/**
 * Data contained inside m=base js file (Cove clients) or m=main js file (Cobalt/Legacy)<br></br>
 * NOTE: Same pattern can be encountered 3 times or more<br></br>
 * We should use the first one because other ones contain wrong client id.
 */
open class ClientData {
    /**
     *  We need first occurrence of the pattern (Android TV device).<br></br>
     *  NOTE: old patterns (if match found) contain wrong client id (Http 401 error).
     */
    private var clientIdValue: String? = null

    /**
     *  We need first occurrence of the pattern (Android TV device).<br></br>
     *  NOTE: old patterns (if match found) contain wrong client id (Http 401 error).
     */
    private var clientSecretValue: String? = null

    open val clientId: String? get() = clientIdValue

    open val clientSecret: String? get() = clientSecretValue

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        clientIdValue = values.firstOf("clientId:\"([-\\w]+\\.apps\\.googleusercontent\\.com)\",\\n?[$\\w]+:\"\\w+\"")
        clientSecretValue = values.firstOf("clientId:\"[-\\w]+\\.apps\\.googleusercontent\\.com\",\\n?[$\\w]+:\"(\\w+)\"")
        return listOf(clientIdValue, clientSecretValue).any { it != null }
    }
}
