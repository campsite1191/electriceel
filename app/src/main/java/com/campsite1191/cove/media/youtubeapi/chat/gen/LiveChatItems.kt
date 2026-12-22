package com.campsite1191.cove.media.youtubeapi.chat.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.TextItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ThumbnailItem

@Serializable
internal data class LiveChatAction(
    val addBannerToLiveChatCommand: AddBannerToLiveChatCommand? = null,
    val addChatItemAction: AddChatItemAction? = null
)

@Serializable
internal data class AddBannerToLiveChatCommand(
    val bannerRenderer: BannerRenderer? = null
)

@Serializable
internal data class AddChatItemAction(
    val item: LiveChatTextMessageRendererItem? = null
)

@Serializable
internal data class LiveChatTextMessageRendererItem(
    val liveChatTextMessageRenderer: LiveChatTextMessageRenderer? = null
)

@Serializable
internal data class LiveChatTextMessageRenderer(
    val message: TextItem? = null,
    val authorName: TextItem? = null,
    val authorPhoto: ThumbnailItem? = null,
    val id: String? = null,
    val authorExternalChannelId: String? = null
)

@Serializable
internal data class LiveChatBannerHeaderRendererItem(
    val liveChatBannerHeaderRenderer: LiveChatBannerHeaderRenderer? = null
)

@Serializable
internal data class LiveChatBannerHeaderRenderer(
    val text: TextItem? = null
)

@Serializable
internal data class BannerRenderer(
    val liveChatBannerRenderer: LiveChatBannerRenderer? = null
)

@Serializable
internal data class LiveChatBannerRenderer(
    val header: LiveChatBannerHeaderRendererItem? = null,
    val contents: LiveChatTextMessageRendererItem? = null
)