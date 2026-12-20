package com.campsite1191.cove.mediaserviceinterfaces

import com.campsite1191.cove.mediaserviceinterfaces.data.ChatItem
import io.reactivex.Observable

interface LiveChatService {
    fun openLiveChatObserve(chatKey: String?): Observable<ChatItem>
}
