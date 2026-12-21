package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem

class ChatReceiverImpl : ChatReceiver {
    private var callback: ChatReceiver.Callback? = null

    override fun addChatItem(chatItem: ChatItem) {
        callback?.onChatItem(chatItem)
    }

    override fun setCallback(callback: ChatReceiver.Callback?) {
        this.callback = callback
    }
}
