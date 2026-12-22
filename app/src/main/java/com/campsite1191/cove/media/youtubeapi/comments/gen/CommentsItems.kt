package com.campsite1191.cove.media.youtubeapi.comments.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ButtonContentWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.NavigationEndpointItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.TextItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ThumbnailItem

@Serializable
internal data class CommentItemWrapper(
    val commentThreadRenderer: CommentThreadRenderer? = null,
    val commentRenderer: CommentRenderer? = null // the active comment
) {
    @Serializable
    data class CommentThreadRenderer(
        val comment: Comment? = null
    ) {
        @Serializable
        data class Comment(
            val commentRenderer: CommentRenderer? = null
        )
    }
}

@Serializable
internal data class CommentRenderer(
    val commentId: String? = null,
    val authorText: TextItem? = null,
    val authorThumbnail: ThumbnailItem? = null,
    val authorBadges: List<AuthorBadge?>? = null,
    val publishedTimeText: TextItem? = null,
    val contentText: TextItem? = null,
    val detailViewEndpoint: NavigationEndpointItem? = null,
    val isLiked: Boolean? = null,
    val voteCount: TextItem? = null,
    val repliesCount: TextItem? = null,
    val actionButtons: ActionButtonsWrapper? = null
) {
    /**
     * A badge after the author's name: the verified check, or the members' one (a heart).
     */
    @Serializable
    data class AuthorBadge(
        val metadataBadgeRenderer: MetadataBadgeRenderer? = null
    ) {
        @Serializable
        data class MetadataBadgeRenderer(
            val icon: BadgeIcon? = null,
            val style: String? = null
        )

        @Serializable
        data class BadgeIcon(
            val iconType: String? = null
        )
    }

    @Serializable
    data class ActionButtonsWrapper(
        val commentActionButtonsRenderer: CommentActionButtonsRenderer? = null
    ) {
        @Serializable
        data class CommentActionButtonsRenderer(
            val likeButton: ButtonContentWrapper? = null,
            val dislikeButton: ButtonContentWrapper? = null
        )
    }
}
