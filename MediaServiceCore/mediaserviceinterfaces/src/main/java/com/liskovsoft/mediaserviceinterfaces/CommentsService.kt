package com.liskovsoft.mediaserviceinterfaces

import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup
import io.reactivex.Observable

@JvmSuppressWildcards
interface CommentsService {
    fun getCommentsObserve(key: String?): Observable<CommentGroup>
    fun toggleLikeObserve(key: String?): Observable<Void>
    fun toggleDislikeObserve(key: String?): Observable<Void>
}
