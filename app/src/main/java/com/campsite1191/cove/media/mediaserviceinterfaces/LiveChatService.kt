package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import kotlinx.coroutines.flow.Flow

interface LiveChatService {
    fun openLiveChatObserve(chatKey: String?): Flow<ChatItem>
}
