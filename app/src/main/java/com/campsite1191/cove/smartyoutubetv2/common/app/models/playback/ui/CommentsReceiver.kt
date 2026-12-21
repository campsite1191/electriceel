package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentItem

interface CommentsReceiver {
    interface Callback {
        fun onCommentGroup(commentGroup: CommentGroup?)

        /**
         * A load failed: the panel says so, and why (see #addError)
         */
        fun onError(message: String?)
        fun onBackup(backup: Backup?)
        fun onSync(commentItem: CommentItem)
    }

    interface Backup

    fun addCommentGroup(commentGroup: CommentGroup?)

    /**
     * A load failed for this reason (e.g. "HTTP 403 (www.youtube.com)"): the panel says so. Null for an answer with nothing in it: the
     * panel says there's nothing there.
     */
    fun addError(reason: String?)
    fun loadBackup(backup: Backup?)
    fun sync(commentItem: CommentItem?)
    fun setCallback(callback: Callback?)
    fun onLoadMore(commentGroup: CommentGroup?)
    fun onStart()
    fun onCommentClicked(commentItem: CommentItem?)
    fun onCommentLongClicked(commentItem: CommentItem?)
    fun onFinish(backup: Backup)
    val loadingMessage: String?
    val errorMessage: String?
}
