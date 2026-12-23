package com.campsite1191.cove.media.youtubeapi.comments.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentItem
import com.campsite1191.cove.media.youtubeapi.comments.gen.CommentsResult
import com.campsite1191.cove.media.youtubeapi.next.gen.getContinuationToken

internal data class CommentGroupImpl(val commentsResult: CommentsResult) : CommentGroup {
    private val itemSectionContinuation by lazy {
        commentsResult.continuationContents?.itemSectionContinuation
    }

    private val commentItemWrappers by lazy {
        itemSectionContinuation?.contents
    }

    private val nextCommentsKeyItem by lazy {
        itemSectionContinuation?.continuations?.getContinuationToken()
    }

    private val commentItems by lazy {
        commentItemWrappers?.mapNotNull { it?.let { CommentItemImpl(it) } }
    }

    override val comments: List<CommentItem?>? get() = commentItems

    override val nextCommentsKey: String? get() = nextCommentsKeyItem

    /**
     * What the answer lacked, from the outside in. An answer that failed isn't one: no group is made of it (see CommentsServiceInt).
     */
    override val emptyReason: String? get() {
        val wrappers = commentItemWrappers

        return when {
            wrappers?.any { it?.commentThreadRenderer?.comment?.commentRenderer != null || it?.commentRenderer != null } == true -> null

            commentsResult.continuationContents == null ->
                if (commentsResult.onResponseReceivedEndpoints != null) {
                    "no continuationContents, onResponseReceivedEndpoints instead"
                } else {
                    "no continuationContents"
                }

            itemSectionContinuation == null -> "no itemSectionContinuation"

            wrappers == null -> "no contents"

            else -> "${wrappers.size} items, none a comment"
        }
    }
}
