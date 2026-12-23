package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface CommentItem {
    val id: String?
    val message: String?
    val authorName: String?

    /**
     * The author has YouTube's verified badge (the check after its name).
     */
    val isAuthorVerified: Boolean get() = false
    val authorPhoto: String?
    val publishedDate: String?
    val nestedCommentsKey: String?
    val isLiked: Boolean
    val likeCount: String?
    val replyCount: String?
    fun isEmpty(): Boolean
}
