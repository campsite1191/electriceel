package com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui

import com.liskovsoft.mediaserviceinterfaces.data.ChatItem

interface ChatReceiver {
    fun interface Callback {
        fun onChatItem(chatItem: ChatItem)
    }

    fun addChatItem(chatItem: ChatItem)
    fun setCallback(callback: Callback?)
}
