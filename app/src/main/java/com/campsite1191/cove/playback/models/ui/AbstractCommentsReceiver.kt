package com.campsite1191.cove.playback.models.ui

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentItem

abstract class AbstractCommentsReceiver(context: Context?) : CommentsReceiver {
    private val context: Context? = context?.applicationContext // Mem leak fix (holds PlaybackActivity)
    private var callback: CommentsReceiver.Callback? = null

    override fun addCommentGroup(commentGroup: CommentGroup?) {
        callback?.onCommentGroup(commentGroup)
    }

    override fun addError(reason: String?) {
        val callback = callback ?: return

        if (reason == null) {
            callback.onCommentGroup(null)
            return
        }

        callback.onError(context?.getString(R.string.comments_failed, reason))
    }

    override fun loadBackup(backup: CommentsReceiver.Backup?) {
        callback?.onBackup(backup)
    }

    override fun sync(commentItem: CommentItem?) {
        // The callback's takes a comment, as the Java one did before it (it failed on a null one)
        callback?.onSync(requireNotNull(commentItem))
    }

    override fun updateCallback(callback: CommentsReceiver.Callback?) {
        this.callback = callback
    }

    override fun onLoadMore(commentGroup: CommentGroup?) {
    }

    override fun onCommentClicked(commentItem: CommentItem?) {
    }

    override fun onCommentLongClicked(commentItem: CommentItem?) {
    }

    override fun onFinish(backup: CommentsReceiver.Backup) {
        updateCallback(null) // Mem leak fix (holds AppDialogActivity)
    }

    override val loadingMessage: String?
        get() {
            val context = context ?: return null

            return context.getString(R.string.loading)
        }

    override val errorMessage: String?
        get() = context?.getString(R.string.section_is_empty)
}
