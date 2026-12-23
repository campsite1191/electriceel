package com.campsite1191.cove.media.youtubeapi.chat

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

internal object LiveChatApiParams {
    fun getLiveChatQuery(chatKey: String): InnertubeRequest = innertubeRequest(AppClient.TV) {
        continuation = chatKey
    }
}
