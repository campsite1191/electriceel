package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import io.reactivex.Observable

interface CommentsService {
    fun getCommentsObserve(key: String?): Observable<CommentGroup>
    fun toggleLikeObserve(key: String?): Observable<Void>
    fun toggleDislikeObserve(key: String?): Observable<Void>
}
