package com.campsite1191.cove.playback.models.ui

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem

interface ChatReceiver {
    fun interface Callback {
        fun onChatItem(chatItem: ChatItem)
    }

    fun addChatItem(chatItem: ChatItem)
    fun updateCallback(callback: Callback?)
}
