package com.campsite1191.cove.media.youtubeapi.innertube.ytcfg

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText

internal class YtCfgResult {
    var ytCfg: String? = null

    internal fun applyRegExp(content: String): Boolean {
        ytCfg = RegExpText(content).firstOf("ytcfg\\.set\\(\\s*(\\{[\\s\\S]*?\\})\\s*\\);")
        return ytCfg != null
    }
}
