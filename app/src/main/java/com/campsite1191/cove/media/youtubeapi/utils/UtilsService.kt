package com.campsite1191.cove.media.youtubeapi.utils

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper

internal object UtilsService {
    private val utilsApi = RetrofitHelper.create(UtilsApi::class.java)

    fun canonicalChannelId(channelId: String?): String? {
        if (channelId == null || !channelId.startsWith("@")) return channelId

        val canonicalChannelId = utilsApi.canonicalChannelId(channelId.substring(1))

        return RetrofitHelper.get(canonicalChannelId)?.channelId
    }
}
