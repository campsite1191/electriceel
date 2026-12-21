package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem

interface ChatReceiver {
    fun interface Callback {
        fun onChatItem(chatItem: ChatItem)
    }

    fun addChatItem(chatItem: ChatItem)
    fun setCallback(callback: Callback?)
}
