package com.liskovsoft.mediaserviceinterfaces.data

interface CommentItem {
    fun getId(): String?
    fun getMessage(): String?
    fun getAuthorName(): String?
    /**
     * The author has YouTube's verified badge (the check after its name).
     */
    fun isAuthorVerified(): Boolean = false
    fun getAuthorPhoto(): String?
    fun getPublishedDate(): String?
    fun getNestedCommentsKey(): String?
    fun isLiked(): Boolean
    fun getLikeCount(): String?
    fun getReplyCount(): String?
    fun isEmpty(): Boolean
}
