package com.liskovsoft.mediaserviceinterfaces

import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import io.reactivex.Observable

@JvmSuppressWildcards
interface LiveChatService {
    fun openLiveChatObserve(chatKey: String?): Observable<ChatItem>
}
