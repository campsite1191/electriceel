package com.campsite1191.cove.media.youtubeapi.utils

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText

internal class ChannelId {
    /**
     * <link rel="canonical" href="https://www.youtube.com/channel/UCsIEFXNO4bxh0hW3-_z2-0g">
     */
    var channelId: String? = null
        private set

    internal fun applyRegExp(content: String): Boolean {
        channelId = RegExpText(content).firstOf("<link rel=\"canonical\" href=\"https://www.youtube.com/channel/([\\w-]+)\">")
        return channelId != null
    }
}
