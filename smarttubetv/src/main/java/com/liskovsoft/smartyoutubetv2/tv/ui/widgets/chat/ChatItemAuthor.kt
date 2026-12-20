package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat

import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem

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
            avatar = chatItem.getAuthorPhoto()
            name = chatItem.getAuthorName()
            id = chatItem.getAuthorName()
        }

        @JvmStatic
        fun from(commentItem: CommentItem): ChatItemAuthor = ChatItemAuthor().apply {
            avatar = commentItem.getAuthorPhoto()
            name = commentItem.getAuthorName()
            id = commentItem.getAuthorName()
        }
    }
}
