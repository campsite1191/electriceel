package com.campsite1191.cove.playback.models.ui

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem

class ChatReceiverImpl : ChatReceiver {
    private var callback: ChatReceiver.Callback? = null

    override fun addChatItem(chatItem: ChatItem) {
        callback?.onChatItem(chatItem)
    }

    override fun updateCallback(callback: ChatReceiver.Callback?) {
        this.callback = callback
    }
}
