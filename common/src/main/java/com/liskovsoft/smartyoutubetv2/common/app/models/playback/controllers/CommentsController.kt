package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import android.content.Context
import android.util.Log
import android.util.Pair
import androidx.annotation.Nullable
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.AbstractCommentsReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver.Backup
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.diagnostics.Plays
import com.liskovsoft.smartyoutubetv2.common.utils.ErrorMessages
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import io.reactivex.disposables.Disposable

class CommentsController : BasePlayerController {
    private var mCommentsAction: Disposable? = null

    /**
     * The next try of a failed load, null for none
     */
    @Nullable
    private var mCommentsRetry: Runnable? = null

    /**
     * The panel the load going on (or its next try) is for, null for none: closed, its load is dropped (see #onPanelClosed)
     */
    @Nullable
    private var mCommentsReceiver: CommentsReceiver? = null

    /**
     * The video of the load going on, recorded with its play (see Plays#onCommentsAsked): null for none
     */
    @Nullable
    private var mLoadingVideoId: String? = null
    private var mLiveChatKey: String? = null
    private var mCommentsKey: String? = null
    private var mCommentCount: String? = null
    private var mTitle: String? = null
    private var mBackup: Pair<String?, Backup?>? = null

    /**
     * The metadata of the video playing came (see #onMetadata): till then the keys are of none, and the comments button waits
     */
    private var mIsMetadataLoaded = false

    constructor() : super()

    constructor(context: Context, metadata: MediaItemMetadata?) : this() {
        setAltContext(context)
        onInit()
        onMetadata(metadata)
    }

    /**
     * Another video: the keys of the previous one are dropped, or its comments were opened while this one's metadata loaded
     */
    override fun onNewVideo(item: Video?) {
        if (item != null && item != getVideo()) {
            mIsMetadataLoaded = false
            mLiveChatKey = null
            mCommentsKey = null
            mCommentCount = null
            mTitle = null
        }
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        mIsMetadataLoaded = true
        mLiveChatKey = metadata?.getLiveChatKey()
        mCommentsKey = metadata?.getCommentsKey()
        mCommentCount = metadata?.getCommentCount()
        mTitle = metadata?.getTitle()
        if (mBackup != null && !Helpers.equals(mBackup!!.first, mCommentsKey)) {
            mBackup = null
        }
    }

    private fun openCommentsDialog() {
        fitVideoIntoDialog()

        disposeActions()

        val commentsKey = mCommentsKey ?: return

        val backupKey = commentsKey

        val player = getPlayer()
        player?.showControls(false)

        val video = player?.getVideo()
        val title = if (video != null) video.getTitleFull() else mTitle

        val commentsReceiver = object : AbstractCommentsReceiver(getContext()) {
            override fun onLoadMore(commentGroup: CommentGroup?) {
                if (commentGroup == null) {
                    return
                }

                loadComments(this, commentGroup.getNextCommentsKey(), Plays.COMMENTS_MORE)
            }

            override fun onStart() {
                val backup = mBackup
                if (backup != null && Helpers.equals(backup.first, mCommentsKey)) {
                    loadBackup(backup.second)
                    return
                }

                loadComments(this, mCommentsKey, Plays.COMMENTS_OPEN)
            }

            override fun onCommentClicked(commentItem: CommentItem?) {
                if (commentItem == null || commentItem.isEmpty()) {
                    return
                }

                val nestedReceiver = object : AbstractCommentsReceiver(getContext()) {
                    override fun onLoadMore(commentGroup: CommentGroup?) {
                        loadComments(this, commentGroup?.getNextCommentsKey(), Plays.COMMENTS_MORE)
                    }

                    override fun onStart() {
                        loadComments(this, commentItem.getNestedCommentsKey(), Plays.COMMENTS_REPLIES)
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
                if (Helpers.equals(backupKey, mCommentsKey)) {
                    mBackup = Pair(mCommentsKey, backup)
                }
            }
        }

        showDialog(commentsReceiver, title)
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_chat) {
            // As the like buttons do (see PlayerUIController)
            if (!mIsMetadataLoaded) {
                MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
                return
            }

            if (mCommentsKey != null && mLiveChatKey == null) {
                openCommentsDialog()
            }

            if (mCommentsKey == null && mLiveChatKey == null) {
                MessageHelpers.showMessage(getContext(), R.string.comments_disabled)
            }
        }
    }

    override fun onEngineReleased() {
        disposeActions()
        mBackup = null
    }

    override fun onFinish() {
        disposeActions()
    }

    /**
     * The load going on, or the next try of a failed one, is dropped
     */
    private fun disposeActions() {
        val retry = mCommentsRetry
        if (retry != null) {
            Utils.removeCallbacks(retry)
            mCommentsRetry = null
        }

        val loadingVideoId = mLoadingVideoId
        if (loadingVideoId != null) {
            Plays.onCommentsDone(loadingVideoId, Plays.COMMENTS_CANCELLED, -1, null, null)
            mLoadingVideoId = null
        }

        mCommentsReceiver = null
        RxHelper.disposeActions(mCommentsAction)
    }

    /**
     * A panel closed: its load is dropped, not another panel's (a comment's replies opened over it)
     */
    private fun onPanelClosed(receiver: CommentsReceiver) {
        if (mCommentsReceiver === receiver) {
            disposeActions()
        }
    }

    /**
     * @param trigger what asked for it, one of the Plays.COMMENTS_ triggers
     */
    private fun loadComments(receiver: CommentsReceiver, commentsKey: String?, trigger: String) {
        loadComments(receiver, commentsKey, trigger, 0)
    }

    /**
     * A failed load is asked again (see COMMENTS_RETRY_MS), the panel saying it loads; then the panel says why, e.g. "HTTP 403
     * (www.youtube.com)". It said "Oops! Nothing here" for any failure, the same as for a video with no comments (NBFFQG45).
     *
     * @param failures of the load before this try
     */
    private fun loadComments(receiver: CommentsReceiver, commentsKey: String?, trigger: String, failures: Int) {
        // Nothing more to load: the panel asks for more as it's scrolled to the end of the last page, whose next key is null. Asked, it
        // was recorded as an empty load each time, and a load going on was dropped for it.
        if (commentsKey == null) {
            return
        }

        disposeActions()

        val video = getVideo()
        val videoId = video?.videoId
        mCommentsReceiver = receiver
        mLoadingVideoId = videoId
        Plays.onCommentsAsked(videoId, if (failures > 0) Plays.COMMENTS_RETRY else trigger)

        mCommentsAction = getCommentsService().getCommentsObserve(commentsKey)
            .subscribe(
                { commentGroup ->
                    mLoadingVideoId = null
                    mCommentsReceiver = null
                    val count = countComments(commentGroup)
                    Plays.onCommentsDone(
                        videoId, if (count > 0) Plays.COMMENTS_OK else Plays.COMMENTS_EMPTY, count,
                        if (count > 0) null else commentGroup.getEmptyReason(), null
                    )
                    receiver.addCommentGroup(commentGroup)
                },
                { error ->
                    mLoadingVideoId = null
                    // Nothing it could read, and no request of it failed: the panel says there's nothing there
                    val isEmpty = ErrorMessages.isEmptyResult(error)
                    val reason = ErrorMessages.describe(error)
                    Log.e(TAG, String.format("Comments not loaded: %s", reason))
                    Plays.onCommentsDone(
                        videoId, if (isEmpty) Plays.COMMENTS_EMPTY else Plays.COMMENTS_FAILED, if (isEmpty) 0 else -1,
                        if (isEmpty) EMPTY_UNREADABLE else null, if (isEmpty) null else reason
                    )

                    if (!isEmpty && failures < COMMENTS_RETRY_MS.size) {
                        mCommentsRetry = Runnable { loadComments(receiver, commentsKey, trigger, failures + 1) }
                        Utils.postDelayed(mCommentsRetry, COMMENTS_RETRY_MS[failures])
                        return@subscribe
                    }

                    mCommentsReceiver = null
                    receiver.addError(if (isEmpty) null else reason)
                }
            )
    }

    /**
     * The video's title, then the number of its comments on a line of its own (the replies of a comment too)
     */
    private fun showDialog(receiver: CommentsReceiver, title: String?) {
        val appDialogPresenter = getAppDialogPresenter()

        appDialogPresenter.appendCommentsCategory(title, getCommentCountText(), UiOptionItem.from(title, receiver))
        //appDialogPresenter.enableTransparent(true);
        appDialogPresenter.showDialog()
    }

    /**
     * E.g. "1.1K comments", null when YouTube doesn't tell the number.<br/>
     * YouTube gives it exactly below a thousand ("212") and shortened above ("1.1K"), so a shortened one takes the plural
     * form of a thousand.
     */
    private fun getCommentCountText(): String? {
        val commentCount = mCommentCount ?: return null
        val context = getContext() ?: return null

        val quantity = if (Helpers.isInteger(commentCount)) Helpers.parseInt(commentCount) else 1_000

        return context.getResources().getQuantityString(R.plurals.comment_count, quantity, commentCount)
    }

    private fun toggleLike(receiver: CommentsReceiver, commentItem: CommentItem?) {
        if (commentItem == null) {
            return
        }

        val myCommentItem = MyCommentItem.from(commentItem)
        myCommentItem.setLiked(!myCommentItem.isLiked())

        receiver.sync(myCommentItem)

        RxHelper.execute(
            getCommentsService().toggleLikeObserve(commentItem.getNestedCommentsKey()),
            { e -> MessageHelpers.showMessage(getContext(), ErrorMessages.describe(e)) }
        )
    }

    private class MyCommentItem(
        private val mId: String?,
        private val mMessage: String?,
        private val mAuthorName: String?,
        private val mAuthorPhoto: String?,
        private val mPublishedDate: String?,
        private val mNestedCommentsKey: String?,
        private var mIsLiked: Boolean,
        private var mLikeCount: String?,
        private val mReplyCount: String?,
        private val mIsEmpty: Boolean
    ) : CommentItem {
        override fun getId(): String? = mId

        override fun getMessage(): String? = mMessage

        override fun getAuthorName(): String? = mAuthorName

        override fun getAuthorPhoto(): String? = mAuthorPhoto

        override fun getPublishedDate(): String? = mPublishedDate

        override fun getNestedCommentsKey(): String? = mNestedCommentsKey

        override fun isLiked(): Boolean = mIsLiked

        fun setLiked(isLiked: Boolean) {
            if (mIsLiked == isLiked) {
                return
            }

            mIsLiked = isLiked

            if (mLikeCount == null) {
                mLikeCount = (0).toString()
            }

            if (Helpers.isInteger(getLikeCount())) {
                var likeCount = Helpers.parseInt(getLikeCount())
                val count = if (isLiked) ++likeCount else --likeCount
                mLikeCount = if (count > 0) count.toString() else null
            }
        }

        override fun getLikeCount(): String? = mLikeCount

        override fun getReplyCount(): String? = mReplyCount

        override fun isEmpty(): Boolean = mIsEmpty

        companion object {
            @JvmStatic
            fun from(commentItem: CommentItem): MyCommentItem = MyCommentItem(
                commentItem.getId(), commentItem.getMessage(), commentItem.getAuthorName(),
                commentItem.getAuthorPhoto(), commentItem.getPublishedDate(), commentItem.getNestedCommentsKey(),
                commentItem.isLiked(), commentItem.getLikeCount(), commentItem.getReplyCount(), commentItem.isEmpty()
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
            val comments = commentGroup.getComments()
            var count = 0

            if (comments != null) {
                for (comment in comments) {
                    if (comment != null && comment.getMessage() != null) {
                        count++
                    }
                }
            }

            return count
        }
    }
}
