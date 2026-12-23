package com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter

import com.campsite1191.cove.media.googlecommon.common.api.FileContent
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import com.campsite1191.cove.media.youtubeapi.app.models.PlayerData
import com.campsite1191.cove.media.youtubeapi.app.models.TvConfig
import com.campsite1191.cove.media.youtubeapi.innertube.ytcfg.YtCfgResult
import com.campsite1191.cove.media.youtubeapi.utils.ChannelId
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoContent
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoUrl

/** Maps each text response type to its explicit parser. No model reflection is involved. */
internal object RegExpResponseParsers {
    fun parser(type: Class<*>): ((String) -> Any?)? = when (type) {
        FileContent::class.java -> { content -> FileContent().takeIf { it.applyRegExp(content) } }
        AppInfo::class.java -> { content -> AppInfo().takeIf { it.applyRegExp(content) } }
        ClientData::class.java -> { content -> ClientData().takeIf { it.applyRegExp(content) } }
        PlayerData::class.java -> { content -> PlayerData().takeIf { it.applyRegExp(content) } }
        TvConfig::class.java -> { content -> TvConfig().takeIf { it.applyRegExp(content) } }
        YtCfgResult::class.java -> { content -> YtCfgResult().takeIf { it.applyRegExp(content) } }
        ChannelId::class.java -> { content -> ChannelId().takeIf { it.applyRegExp(content) } }
        DashInfoContent::class.java -> { content -> DashInfoContent().takeIf { it.applyRegExp(content) } }
        DashInfoUrl::class.java -> { content -> DashInfoUrl().takeIf { it.applyRegExp(content) } }
        else -> null
    }
}
