package com.campsite1191.cove.media.youtubeapi.chat.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import com.campsite1191.cove.media.youtubeapi.chat.gen.LiveChatAction
import com.campsite1191.cove.media.youtubeapi.common.models.gen.optimalResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.common.models.gen.textValue

internal data class ChatItemImpl(val liveChatAction: LiveChatAction) : ChatItem {
    private val messageRenderer by lazy {
        liveChatAction.addChatItemAction?.item?.liveChatTextMessageRenderer
            ?: liveChatAction.addBannerToLiveChatCommand?.bannerRenderer?.liveChatBannerRenderer?.contents?.liveChatTextMessageRenderer
    }

    override val id: String? get() {
        return messageRenderer?.id
    }

    override val message: String? get() {
        return messageRenderer?.message?.textValue
    }

    override val authorName: String? get() {
        return messageRenderer?.authorName?.textValue
    }

    override val authorPhoto: String? get() {
        return messageRenderer?.authorPhoto?.optimalResThumbnailUrl
    }
}
