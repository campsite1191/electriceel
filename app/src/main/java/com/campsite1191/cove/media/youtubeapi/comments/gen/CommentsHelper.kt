package com.campsite1191.cove.media.youtubeapi.comments.gen

import com.campsite1191.cove.media.youtubeapi.common.models.gen.accessibilityLabel
import com.campsite1191.cove.media.youtubeapi.common.models.gen.continuations
import com.campsite1191.cove.media.youtubeapi.common.models.gen.defaultParams
import com.campsite1191.cove.media.youtubeapi.common.models.gen.toggleParams
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken

internal val CommentsResult.comments: List<CommentItemWrapper?>? get() = continuationContents?.itemSectionContinuation?.contents
internal val CommentsResult.continuationKey: String? get() = continuationContents?.itemSectionContinuation?.continuations
    ?.continuationToken
internal val CommentsResult.activeCommentItem: CommentRenderer? get() = comments?.getOrNull(0)?.commentRenderer

internal val CommentItemWrapper.commentItem get() = commentThreadRenderer?.comment?.commentRenderer

internal val CommentRenderer.continuationKey get() = detailViewEndpoint?.continuations?.continuationToken
internal val CommentRenderer.continuationLabel get() = repliesCount?.accessibilityLabel
internal val CommentRenderer.likeParams get() = actionButtons?.commentActionButtonsRenderer?.likeButton?.toggleButtonRenderer?.defaultParams
internal val CommentRenderer.unLikeParams get() = actionButtons?.commentActionButtonsRenderer?.likeButton?.toggleButtonRenderer?.toggleParams
internal val CommentRenderer.dislikeParams get() = actionButtons?.commentActionButtonsRenderer?.dislikeButton?.toggleButtonRenderer?.defaultParams
internal val CommentRenderer.unDislikeParams get() = actionButtons?.commentActionButtonsRenderer?.dislikeButton?.toggleButtonRenderer?.toggleParams
