package com.campsite1191.cove.media.youtubeapi.chat

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import okhttp3.RequestBody

internal object LiveChatApiParams {
    fun getLiveChatQuery(chatKey: String): RequestBody {
        val chatData = String.format("\"continuation\":\"%s\"", chatKey)
        return PostDataHelper.createQueryTV(chatData)
    }
}
