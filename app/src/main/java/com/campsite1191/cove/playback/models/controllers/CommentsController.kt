package com.campsite1191.cove.playback.models.controllers

import android.content.Context
import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.CommentItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.ui.AbstractCommentsReceiver
import com.campsite1191.cove.playback.models.ui.CommentsReceiver
import com.campsite1191.cove.playback.models.ui.CommentsReceiver.Backup
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import kotlinx.coroutines.Job

class CommentsController : BasePlayerController {
    private var commentsAction: Job? = null

    /**
     * The next try of a failed load, null for none
     */
    private var commentsRetry: Runnable? = null

    /**
     * The panel the load going on (or its next try) is for, null for none: closed, its load is dropped (see #onPanelClosed)
     */
    private var commentsReceiverValue: CommentsReceiver? = null

    private var liveChatKeyValue: String? = null
    private var commentsKeyValue: String? = null
    private var commentCountValue: String? = null
    private var titleValue: String? = null
    private var backupValue: Pair<String?, Backup?>? = null

    /**
     * The metadata of the video playing came (see #onMetadata): till then the keys are of none, and the comments button waits
     */
    private var isMetadataLoaded = false

    constructor() : super()

    constructor(context: Context, metadata: MediaItemMetadata?) : this() {
        updateAltContext(context)
        onInit()
        onMetadata(metadata)
    }

    /**
     * Another video: the keys of the previous one are dropped, or its comments were opened while this one's metadata loaded
     */
    override fun onNewVideo(item: Video?) {
        if (item != null && item != videoProp) {
            isMetadataLoaded = false
            liveChatKeyValue = null
            commentsKeyValue = null
            commentCountValue = null
            titleValue = null
        }
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        isMetadataLoaded = true
        liveChatKeyValue = metadata?.liveChatKey
        commentsKeyValue = metadata?.commentsKey
        commentCountValue = metadata?.commentCount
        titleValue = metadata?.title
        if (backupValue != null && !Helpers.equals(requireNotNull(backupValue).first, commentsKeyValue)) {
            backupValue = null
        }
    }

    private fun openCommentsDialog() {
        fitVideoIntoDialog()

        disposeActions()

        val commentsKey = commentsKeyValue ?: return

        val backupKey = commentsKey

        val player = playerProp
        player?.showControls(false)

        val video = player?.videoProp
        val title = if (video != null) video.titleFull else titleValue

        val commentsReceiver = object : AbstractCommentsReceiver(contextValue) {
            override fun onLoadMore(commentGroup: CommentGroup?) {
                if (commentGroup == null) {
                    return
                }

                loadComments(this, commentGroup.nextCommentsKey)
            }

            override fun onStart() {
                val backup = backupValue
                if (backup != null && Helpers.equals(backup.first, commentsKeyValue)) {
                    loadBackup(backup.second)
                    return
                }

                loadComments(this, commentsKeyValue)
            }

            override fun onCommentClicked(commentItem: CommentItem?) {
                if (commentItem == null || commentItem.isEmpty()) {
                    return
                }

                val nestedReceiver = object : AbstractCommentsReceiver(contextValue) {
                    override fun onLoadMore(commentGroup: CommentGroup?) {
                        loadComments(this, commentGroup?.nextCommentsKey)
                    }

                    override fun onStart() {
                        loadComments(this, commentItem.nestedCommentsKey)
                    }

                    override fun onCommentLongClicked(commentItem: CommentItem?) {
                        toggleLike(this, commentItem)
                    }

                    override fun onFinish(backup: Backup) {
                        super.onFinish(backup)
                        onPanelClosed(this)
                    }
                }

                showDialog(nestedReceiver, title)
            }

            override fun onCommentLongClicked(commentItem: CommentItem?) {
                toggleLike(this, commentItem)
            }

            override fun onFinish(backup: Backup) {
                super.onFinish(backup)
                onPanelClosed(this)
                if (Helpers.equals(backupKey, commentsKeyValue)) {
                    backupValue = Pair(commentsKeyValue, backup)
                }
            }
        }

        showDialog(commentsReceiver, title)
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_chat) {
            // As the like buttons do (see PlayerUIController)
            if (!isMetadataLoaded) {
                MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
                return
            }

            if (commentsKeyValue != null && liveChatKeyValue == null) {
                openCommentsDialog()
            }

            if (commentsKeyValue == null && liveChatKeyValue == null) {
                MessageHelpers.showMessage(contextValue, R.string.comments_disabled)
            }
        }
    }

    override fun onEngineReleased() {
        disposeActions()
        backupValue = null
    }

    override fun onFinish() {
        disposeActions()
    }

    /**
     * The load going on, or the next try of a failed one, is dropped
     */
    private fun disposeActions() {
        val retry = commentsRetry
        if (retry != null) {
            Utils.removeCallbacks(retry)
            commentsRetry = null
        }

        commentsReceiverValue = null
        Coroutines.disposeActions(commentsAction)
    }

    /**
     * A panel closed: its load is dropped, not another panel's (a comment's replies opened over it)
     */
    private fun onPanelClosed(receiver: CommentsReceiver) {
        if (commentsReceiverValue === receiver) {
            disposeActions()
        }
    }

    private fun loadComments(receiver: CommentsReceiver, commentsKey: String?) {
        loadComments(receiver, commentsKey, 0)
    }

    /**
     * A failed load is asked again (see COMMENTS_RETRY_MS), the panel saying it loads; then the panel says why, e.g. "HTTP 403
     * (www.youtube.com)". It said "Oops! Nothing here" for any failure, the same as for a video with no comments (NBFFQG45).
     *
     * @param failures of the load before this try
     */
    private fun loadComments(receiver: CommentsReceiver, commentsKey: String?, failures: Int) {
        // Nothing more to load: the panel asks for more as it's scrolled to the end of the last page, whose next key is null.
        if (commentsKey == null) {
            return
        }

        disposeActions()

        commentsReceiverValue = receiver

        commentsAction = commentsService.getCommentsObserve(commentsKey)
            .subscribe(
                { commentGroup ->
                    commentsReceiverValue = null
                    receiver.addCommentGroup(commentGroup)
                },
                { error ->
                    // Nothing it could read, and no request of it failed: the panel says there's nothing there
                    val isEmpty = ErrorMessages.isEmptyResult(error)
                    val reason = ErrorMessages.describe(error)
                    Log.e(TAG, String.format("Comments not loaded: %s", reason))

                    if (!isEmpty && failures < COMMENTS_RETRY_MS.size) {
                        commentsRetry = { loadComments(receiver, commentsKey, failures + 1) }
                        Utils.postDelayed(commentsRetry, COMMENTS_RETRY_MS[failures])
                        return@subscribe
                    }

                    commentsReceiverValue = null
                    receiver.addError(if (isEmpty) null else reason)
                }
            )
    }

    /**
     * The video's title, then the number of its comments on a line of its own (the replies of a comment too)
     */
    private fun showDialog(receiver: CommentsReceiver, title: String?) {
        val appDialogPresenter = appDialogPresenter

        appDialogPresenter.appendCommentsCategory(title, commentCountText, UiOptionItem.from(title, receiver))
        // appDialogPresenter.enableTransparent(true);
        appDialogPresenter.showDialog()
    }

    /**
     * E.g. "1.1K comments", null when YouTube doesn't tell the number.<br/>
     * YouTube gives it exactly below a thousand ("212") and shortened above ("1.1K"), so a shortened one takes the plural
     * form of a thousand.
     */
    private val commentCountText: String? get() {
        val commentCount = commentCountValue ?: return null
        val context = contextValue ?: return null

        val quantity = if (Helpers.isInteger(commentCount)) Helpers.parseInt(commentCount) else 1_000

        return context.getResources().getQuantityString(R.plurals.comment_count, quantity, commentCount)
    }

    private fun toggleLike(receiver: CommentsReceiver, commentItem: CommentItem?) {
        if (commentItem == null) {
            return
        }

        val myCommentItem = MyCommentItem.from(commentItem)
        myCommentItem.updateLiked(!myCommentItem.isLiked)

        receiver.sync(myCommentItem)

        Coroutines.execute(
            commentsService.toggleLikeObserve(commentItem.nestedCommentsKey),
            { e -> MessageHelpers.showMessage(contextValue, ErrorMessages.describe(e)) }
        )
    }

    private class MyCommentItem(
        private val idValue: String?,
        private val messageValue: String?,
        private val authorNameValue: String?,
        private val authorPhotoValue: String?,
        private val publishedDateValue: String?,
        private val nestedCommentsKeyValue: String?,
        private var isLikedValue: Boolean,
        private var likeCountValue: String?,
        private val replyCountValue: String?,
        private val isEmptyValue: Boolean
    ) : CommentItem {
        override val id: String? get() = idValue

        override val message: String? get() = messageValue

        override val authorName: String? get() = authorNameValue

        override val authorPhoto: String? get() = authorPhotoValue

        override val publishedDate: String? get() = publishedDateValue

        override val nestedCommentsKey: String? get() = nestedCommentsKeyValue

        override val isLiked: Boolean get() = isLikedValue

        fun updateLiked(isLiked: Boolean) {
            if (isLikedValue == isLiked) {
                return
            }

            isLikedValue = isLiked

            if (likeCountValue == null) {
                likeCountValue = (0).toString()
            }

            if (Helpers.isInteger(likeCount)) {
                var likeCount = Helpers.parseInt(likeCount)
                val count = if (isLiked) ++likeCount else --likeCount
                likeCountValue = if (count > 0) count.toString() else null
            }
        }

        override val likeCount: String? get() = likeCountValue

        override val replyCount: String? get() = replyCountValue

        override fun isEmpty(): Boolean = isEmptyValue

        companion object {
            fun from(commentItem: CommentItem): MyCommentItem = MyCommentItem(
                commentItem.id, commentItem.message, commentItem.authorName,
                commentItem.authorPhoto, commentItem.publishedDate, commentItem.nestedCommentsKey,
                commentItem.isLiked, commentItem.likeCount, commentItem.replyCount, commentItem.isEmpty()
            )
        }
    }

    companion object {
        private val TAG = CommentsController::class.java.simpleName

        /**
         * A failed load is asked again after these, then the panel says why (see #loadComments). YouTube's /next refused the app with
         * HTTP 403 for 3.5 min, and the video's metadata loads that went through did on their second and third try, 2 and 5 s later
         * (NBFFQG45 DY1kYCNcw7Q, 0NT_XhIu538).
         */
        private val COMMENTS_RETRY_MS = longArrayOf(2_000, 5_000)

        /**
         * Of an answer with nothing it could read (see ErrorMessages#isEmptyResult)
         */
        private const val EMPTY_UNREADABLE = "nothing readable"

        /**
         * Its items that are comments: an item with no text isn't one
         */
        private fun countComments(commentGroup: CommentGroup): Int {
            val comments = commentGroup.comments
            var count = 0

            if (comments != null) {
                for (comment in comments) {
                    if (comment != null && comment.message != null) {
                        count++
                    }
                }
            }

            return count
        }
    }
}
