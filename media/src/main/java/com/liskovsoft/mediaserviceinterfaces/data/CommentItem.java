package com.liskovsoft.mediaserviceinterfaces.data;

import androidx.annotation.Nullable;

public interface CommentItem {
    @Nullable
    String getId();
    @Nullable
    String getMessage();
    @Nullable
    String getAuthorName();
    /**
     * The author has YouTube's verified badge (the check after its name).
     */
    default boolean isAuthorVerified() {
        return false;
    }
    @Nullable
    String getAuthorPhoto();
    @Nullable
    String getPublishedDate();
    @Nullable
    String getNestedCommentsKey();
    boolean isLiked();
    @Nullable
    String getLikeCount();
    @Nullable
    String getReplyCount();
    boolean isEmpty();
}
