package com.liskovsoft.youtubeapi.chat.impl

import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import com.liskovsoft.youtubeapi.chat.gen.LiveChatAction
import com.liskovsoft.youtubeapi.common.models.gen.getOptimalResThumbnailUrl
import com.liskovsoft.youtubeapi.common.models.gen.getText

internal data class ChatItemImpl(val liveChatAction: LiveChatAction): ChatItem {
    private val messageRenderer by lazy {
        liveChatAction.addChatItemAction?.item?.liveChatTextMessageRenderer ?:
        liveChatAction.addBannerToLiveChatCommand?.bannerRenderer?.liveChatBannerRenderer?.contents?.liveChatTextMessageRenderer
    }

    override val id: String? get() {
        return messageRenderer?.id
    }

    override val message: String? get() {
        return messageRenderer?.message?.getText()
    }

    override val authorName: String? get() {
        return messageRenderer?.authorName?.getText()
    }

    override val authorPhoto: String? get() {
        return messageRenderer?.authorPhoto?.getOptimalResThumbnailUrl()
    }
}
