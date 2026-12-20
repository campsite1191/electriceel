package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import android.content.Context
import com.campsite1191.cove.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.mediaserviceinterfaces.data.CommentItem
import com.campsite1191.cove.smartyoutubetv2.common.R

abstract class AbstractCommentsReceiver(context: Context?) : CommentsReceiver {
    private val mContext: Context? = context?.applicationContext // Mem leak fix (holds PlaybackActivity)
    private var mCallback: CommentsReceiver.Callback? = null

    override fun addCommentGroup(commentGroup: CommentGroup?) {
        mCallback?.onCommentGroup(commentGroup)
    }

    override fun addError(reason: String?) {
        val callback = mCallback ?: return

        if (reason == null) {
            callback.onCommentGroup(null)
            return
        }

        callback.onError(mContext?.getString(R.string.comments_failed, reason))
    }

    override fun loadBackup(backup: CommentsReceiver.Backup?) {
        mCallback?.onBackup(backup)
    }

    override fun sync(commentItem: CommentItem?) {
        // The callback's takes a comment, as the Java one did before it (it failed on a null one)
        mCallback?.onSync(commentItem!!)
    }

    override fun setCallback(callback: CommentsReceiver.Callback?) {
        mCallback = callback
    }

    override fun onLoadMore(commentGroup: CommentGroup?) {
    }

    override fun onCommentClicked(commentItem: CommentItem?) {
    }

    override fun onCommentLongClicked(commentItem: CommentItem?) {
    }

    override fun onFinish(backup: CommentsReceiver.Backup) {
        setCallback(null) // Mem leak fix (holds AppDialogActivity)
    }

    override val loadingMessage: String?
        get() {
            val context = mContext ?: return null

            return context.getString(R.string.loading)
        }

    override val errorMessage: String?
        get() = mContext?.getString(R.string.section_is_empty)
}
