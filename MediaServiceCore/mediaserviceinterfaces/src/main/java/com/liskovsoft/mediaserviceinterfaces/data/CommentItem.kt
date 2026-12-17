package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface CommentItem {
    val id: String?
    val message: String?
    val authorName: String?
    val authorPhoto: String?
    val publishedDate: String?
    val nestedCommentsKey: String?
    val isLiked: Boolean
    val likeCount: String?
    val replyCount: String?
    val isEmpty: Boolean
}
