package com.campsite1191.cove.media.youtubeapi.comments

import com.campsite1191.cove.media.googlecommon.common.helpers.NextExchanges
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.media.youtubeapi.comments.gen.getActiveCommentItem
import com.campsite1191.cove.media.youtubeapi.comments.gen.getDislikeParams
import com.campsite1191.cove.media.youtubeapi.comments.gen.getLikeParams
import com.campsite1191.cove.media.youtubeapi.comments.gen.getUnLikeParams
import com.campsite1191.cove.media.youtubeapi.comments.impl.CommentGroupImpl

internal object CommentsServiceInt {
    private val mApi = RetrofitHelper.create(CommentsApi::class.java)

    fun getComments(key: String): CommentGroup? {
        val commentsResult = NextExchanges.purpose(NextExchanges.PURPOSE_COMMENTS) { getCommentsResult(key) }
        return commentsResult?.let { CommentGroupImpl(it) }
    }

    fun toggleLike(key: String) {
        val commentsResult = NextExchanges.purpose(NextExchanges.PURPOSE_COMMENT_LIKE) { getCommentsResult(key) }
        val activeCommentItem = commentsResult?.getActiveCommentItem()
        val likeParam = activeCommentItem?.let { if (it.isLiked == true) it.getUnLikeParams() else it.getLikeParams() }
        likeParam?.let { getActionResult(it) }
    }

    fun toggleDislike(key: String) {
        val commentsResult = NextExchanges.purpose(NextExchanges.PURPOSE_COMMENT_LIKE) { getCommentsResult(key) }
        val likeParam = commentsResult?.getActiveCommentItem()?.getDislikeParams()
        likeParam?.let { getActionResult(it) }
    }

    private fun getCommentsResult(commentsKey: String) = RetrofitHelper.get(mApi.getComments(CommentsApiParams.getCommentsQuery(commentsKey)))

    private fun getActionResult(actionKey: String) = RetrofitHelper.get(mApi.commentAction(CommentsApiParams.getActionQuery(actionKey)))
}
