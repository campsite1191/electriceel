package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat;

import com.liskovsoft.mediaserviceinterfaces.data.ChatItem;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;

public class ChatItemAuthor {
    private String mId;
    private String mName;
    private String mAvatar;

    public static ChatItemAuthor from(ChatItem chatItem) {
        ChatItemAuthor author = new ChatItemAuthor();
        author.mAvatar = chatItem.getAuthorPhoto();
        author.mName = chatItem.getAuthorName();
        author.mId = chatItem.getAuthorName();

        return author;
    }

    public static ChatItemAuthor from(CommentItem commentItem) {
        ChatItemAuthor author = new ChatItemAuthor();
        author.mAvatar = commentItem.getAuthorPhoto();
        author.mName = commentItem.getAuthorName();
        author.mId = commentItem.getAuthorName();

        return author;
    }

    public String getId() {
        return mId;
    }

    public String getName() {
        return mName;
    }

    public String getAvatar() {
        return mAvatar;
    }
}
