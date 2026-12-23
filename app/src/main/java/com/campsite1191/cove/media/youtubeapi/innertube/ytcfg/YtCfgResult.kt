package com.campsite1191.cove.media.youtubeapi.innertube.ytcfg

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExp

internal class YtCfgResult {
    @RegExp("ytcfg\\.set\\(\\s*(\\{[\\s\\S]*?\\})\\s*\\);")
    var ytCfg: String? = null
}
