package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import kotlinx.coroutines.flow.Flow

interface CommentsService {
    fun getCommentsObserve(key: String?): Flow<CommentGroup>
    fun toggleLikeObserve(key: String?): Flow<Unit>
    fun toggleDislikeObserve(key: String?): Flow<Unit>
}
