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
    private val mLiveChatServiceInt: LiveChatServiceInt = LiveChatServiceInt

    override fun openLiveChatObserve(chatKey: String?): Flow<ChatItem> {
        return callbackFlow {
            // A thread of its own: the chat reads forever (see the old createLong)
            launch(start = CoroutineStart.UNDISPATCHED) {
                mLiveChatServiceInt.openLiveChat(
                    chatKey!!,
                    object : LiveChatServiceInt.OnChatItem {
                        override fun onChatItem(chatItem: ChatItem) {
                            trySend(chatItem)
                        }
                    }
                )
            }

            awaitClose { }
        }.flowOn(Dispatchers.IO)
    }

    companion object {
        private var sInstance: YouTubeLiveChatService? = null

        @JvmStatic
        fun instance(): YouTubeLiveChatService {
            if (sInstance == null) {
                sInstance = YouTubeLiveChatService()
            }

            return sInstance!!
        }
    }
}
