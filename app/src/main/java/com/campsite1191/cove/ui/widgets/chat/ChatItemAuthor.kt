package com.campsite1191.cove.ui.widgets.chat

import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentItem

class ChatItemAuthor {
    var id: String? = null
        private set
    var name: String? = null
        private set
    var avatar: String? = null
        private set

    companion object {
        @JvmStatic
        fun from(chatItem: ChatItem): ChatItemAuthor = ChatItemAuthor().apply {
            avatar = chatItem.authorPhoto
            name = chatItem.authorName
            id = chatItem.authorName
        }

        @JvmStatic
        fun from(commentItem: CommentItem): ChatItemAuthor = ChatItemAuthor().apply {
            avatar = commentItem.authorPhoto
            name = commentItem.authorName
            id = commentItem.authorName
        }
    }
}
