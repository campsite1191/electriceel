package com.campsite1191.cove.media.youtubeapi.service

import com.campsite1191.cove.media.mediaserviceinterfaces.LiveChatService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.chat.LiveChatServiceInt
import io.reactivex.Observable

internal class YouTubeLiveChatService private constructor() : LiveChatService {
    private val mLiveChatServiceInt: LiveChatServiceInt = LiveChatServiceInt

    override fun openLiveChatObserve(chatKey: String?): Observable<ChatItem> {
        return RxHelper.createLong { emitter ->
            mLiveChatServiceInt.openLiveChat(
                chatKey!!,
                object : LiveChatServiceInt.OnChatItem {
                    override fun onChatItem(chatItem: ChatItem) {
                        emitter.onNext(chatItem)
                    }
                }
            )

            emitter.onComplete()
        }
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
