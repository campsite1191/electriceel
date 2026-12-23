package com.campsite1191.cove.media.youtubeapi.service

import com.campsite1191.cove.media.mediaserviceinterfaces.CommentsService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.media.youtubeapi.comments.CommentsServiceInt
import com.campsite1191.cove.util.coroutines.Coroutines
import kotlinx.coroutines.flow.Flow

internal object YouTubeCommentsService : CommentsService {
    private fun getComments(key: String?): CommentGroup? {
        return key?.let { CommentsServiceInt.getComments(key) }
    }

    private fun toggleLike(key: String?) {
        key?.let { CommentsServiceInt.toggleLike(key) }
    }

    private fun toggleDislike(key: String?) {
        key?.let { CommentsServiceInt.toggleDislike(key) }
    }

    override fun getCommentsObserve(key: String?): Flow<CommentGroup> {
        return Coroutines.fromCallable { getComments(key) }
    }

    override fun toggleLikeObserve(key: String?): Flow<Unit> {
        return Coroutines.fromRunnable { toggleLike(key) }
    }

    override fun toggleDislikeObserve(key: String?): Flow<Unit> {
        return Coroutines.fromRunnable { toggleDislike(key) }
    }
}
