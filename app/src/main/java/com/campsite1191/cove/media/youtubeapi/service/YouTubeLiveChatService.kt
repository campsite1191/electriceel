package com.campsite1191.cove.media.youtubeapi.service

import com.campsite1191.cove.media.mediaserviceinterfaces.LiveChatService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import com.campsite1191.cove.media.youtubeapi.chat.LiveChatServiceInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

internal class YouTubeLiveChatService private constructor() : LiveChatService {
    private val liveChatServiceInt: LiveChatServiceInt = LiveChatServiceInt

    override fun openLiveChatObserve(chatKey: String?): Flow<ChatItem> = callbackFlow {
        // A thread of its own: the chat reads forever (see the old createLong)
        launch(start = CoroutineStart.UNDISPATCHED) {
            liveChatServiceInt.openLiveChat(
                requireNotNull(chatKey),
                object : LiveChatServiceInt.OnChatItem {
                    override fun onChatItem(chatItem: ChatItem) {
                        trySend(chatItem)
                    }
                }
            )
        }

        awaitClose { }
    }.flowOn(Dispatchers.IO)

    companion object {
        private var singleton: YouTubeLiveChatService? = null

        val instance: YouTubeLiveChatService
            get() {

                if (singleton == null) {
                    singleton = YouTubeLiveChatService()
                }

                return requireNotNull(singleton)
                    }
    }
}
