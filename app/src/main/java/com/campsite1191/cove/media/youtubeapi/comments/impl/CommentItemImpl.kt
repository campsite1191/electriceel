package com.campsite1191.cove.media.youtubeapi.comments.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentItem
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentItemWrapper
import com.campsite1191.cove.media.youtubeapi.comments.gen.continuationKey
import com.campsite1191.cove.media.youtubeapi.comments.gen.continuationLabel
import com.campsite1191.cove.media.youtubeapi.common.models.gen.optimalResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.common.models.gen.textValue
import com.campsite1191.cove.util.helpers.Helpers

internal data class CommentItemImpl(val commentItemWrapper: CommentItemWrapper) : CommentItem {
    private val commentRenderer by lazy {
        commentItemWrapper.commentThreadRenderer?.comment?.commentRenderer
    }

    private val idItem by lazy { commentRenderer?.commentId }

    private val messageIem by lazy { commentRenderer?.contentText?.textValue }

    private val authorNameItem by lazy { commentRenderer?.authorText?.textValue }

    private val authorPhotoItem by lazy { commentRenderer?.authorThumbnail?.optimalResThumbnailUrl }

    private val publishedDateItem by lazy { commentRenderer?.publishedTimeText?.textValue }

    private val nestedCommentKeyItem by lazy { commentRenderer?.continuationKey }

    private val replyCountItem by lazy { commentRenderer?.continuationLabel?.replace(" ", Helpers.NON_BREAKING_SPACE) }

    private val isLikedItem by lazy { commentRenderer?.isLiked ?: false }

    private val likeCountItem by lazy { commentRenderer?.voteCount?.textValue }

    private val isAuthorVerifiedItem by lazy {
        commentRenderer?.authorBadges?.any { badge ->
            val renderer = badge?.metadataBadgeRenderer
            renderer?.icon?.iconType == VERIFIED_ICON || renderer?.style == VERIFIED_STYLE
        } ?: false
    }

    override val id: String? get() = idItem

    override val message: String? get() = messageIem

    override val authorName: String? get() = authorNameItem

    override val isAuthorVerified: Boolean get() = isAuthorVerifiedItem

    override val authorPhoto: String? get() = authorPhotoItem

    override val publishedDate: String? get() = publishedDateItem

    override val nestedCommentsKey: String? get() = nestedCommentKeyItem

    override val isLiked: Boolean get() = isLikedItem

    override val likeCount: String? get() = likeCountItem

    override val replyCount: String? get() = replyCountItem

    override fun isEmpty(): Boolean = replyCountItem == null || nestedCommentKeyItem == null // empty replies fix

    private companion object {
        // The verified badge, by its check icon (not translated) or its style
        private const val VERIFIED_ICON = "CHECK_CIRCLE_THICK"
        private const val VERIFIED_STYLE = "BADGE_STYLE_TYPE_VERIFIED"
    }
}
