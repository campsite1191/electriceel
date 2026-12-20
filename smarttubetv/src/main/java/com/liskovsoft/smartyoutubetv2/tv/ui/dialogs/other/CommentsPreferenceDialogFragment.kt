package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.preference.DialogPreference
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver.Backup
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.ChatListState
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.createChatListState
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.setChatListContent
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.ChatItemMessage
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

class CommentsPreferenceDialogFragment : LeanbackPreferenceDialogFragment() {
    private var isTransparent = false
    private var commentsReceiver: CommentsReceiver? = null
    private var dialogTitle: CharSequence? = null
    private var dialogMessage: CharSequence? = null
    private var currentGroup: CommentGroup? = null
    private var backupMessages: List<ChatItemMessage>? = null
    private var focusedMessage: ChatItemMessage? = null
    private val chatState = ChatListState()
    private val listState = createChatListState()

    private class CommentsBackup(
        val backupMessages: List<ChatItemMessage>?,
        val focusedMessage: ChatItemMessage?,
        val currentGroup: CommentGroup?,
    ) : Backup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            val preference = preference as DialogPreference
            dialogTitle = preference.dialogTitle
            dialogMessage = preference.dialogMessage
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.chat_preference_fragment, container, false)

        val title = dialogTitle
        if (!TextUtils.isEmpty(title)) {
            view.findViewById<TextView>(R.id.decor_title).text = title
        }

        // The number of comments under the title. Every comments panel has the line, so the comments start at the same
        // place when YouTube doesn't tell the number.
        val subtitleView = view.findViewById<TextView>(R.id.decor_subtitle)
        subtitleView.text = dialogMessage
        subtitleView.visibility = if (TextUtils.isEmpty(dialogMessage)) View.INVISIBLE else View.VISIBLE

        val receiver = commentsReceiver ?: return view

        val messagesList = view.findViewById<ComposeView>(R.id.messagesList)
        // The dialog's view tree has no owners of its own (a platform fragment): Compose takes the activity's
        val host = activity
        if (host is LifecycleOwner) {
            messagesList.setViewTreeLifecycleOwner(host)
        }
        if (host is SavedStateRegistryOwner) {
            messagesList.setViewTreeSavedStateRegistryOwner(host)
        }
        messagesList.setChatListContent(
            chatState,
            listState,
            { message -> receiver.onCommentClicked(message.commentItem) },
            { message -> receiver.onCommentLongClicked(message.commentItem) },
            { receiver.onLoadMore(currentGroup) },
        )
        messagesList.requestFocus() // hold focus even when there's no messages
        chatState.loadingMessage = receiver.loadingMessage

        receiver.setCallback(object : CommentsReceiver.Callback {
            override fun onCommentGroup(commentGroup: CommentGroup?) {
                val comments = commentGroup?.getComments()
                if (commentGroup == null || comments == null) {
                    chatState.loadingMessage = receiver.errorMessage
                    return
                }

                for (commentItem in comments) {
                    if (ChatItemMessage.shouldSplit(commentItem)) {
                        for (splitItem in ChatItemMessage.fromSplit(view.context, commentItem!!)) {
                            appendMessage(splitItem)
                        }
                    } else {
                        appendMessage(ChatItemMessage.from(view.context, commentItem!!))
                    }
                }

                if (chatState.messages.isEmpty()) { // No comments under the video
                    chatState.loadingMessage = receiver.errorMessage
                }

                currentGroup = commentGroup

                // Fix small replies list that can be continued (Show more replies link).
                // On the such list 'onLoadMore' isn't called.
                if (chatState.messages.size <= 10 && commentGroup.getNextCommentsKey() != null) {
                    receiver.onLoadMore(currentGroup)
                }
            }

            override fun onError(message: String?) {
                // Comments already in the panel (more of them asked) stay: a message says it
                if (chatState.messages.isNotEmpty()) {
                    MessageHelpers.showLongMessage(view.context, message)
                    return
                }

                chatState.loadingMessage = message
            }

            override fun onBackup(backup: Backup?) {
                val commentsBackup = backup as CommentsBackup? ?: return
                backupMessages = commentsBackup.backupMessages
                focusedMessage = commentsBackup.focusedMessage
                currentGroup = commentsBackup.currentGroup
                chatState.addToEnd(backupMessages)
                chatState.focusedId = focusedMessage?.id

                if (chatState.messages.isEmpty()) { // No comments under the video
                    chatState.loadingMessage = receiver.errorMessage
                }
            }

            override fun onSync(commentItem: CommentItem) {
                syncMessage(ChatItemMessage.from(view.context, commentItem!!))
            }
        })

        val backup = backupMessages
        if (backup == null) {
            receiver.onStart()
        } else {
            chatState.addToEnd(backup)
            chatState.focusedId = focusedMessage?.id
        }

        if (isTransparent) {
            // Enable transparent shadow outline on parent (R.id.settings_preference_fragment_container)
            ViewUtil.enableTransparentDialog(activity, parentFragment?.view)
            // Enable transparency on child fragment itself (isn't attached to parent yet)
            ViewUtil.enableTransparentDialog(activity, view)
        }

        if (PlayerTweaksData.instance(activity).isCommentsPlacedLeft) {
            ViewUtil.enableLeftDialog(activity, container)
        }

        return view
    }

    private fun appendMessage(message: ChatItemMessage) {
        chatState.addToEnd(listOf(message))

        if (focusedMessage == null && isFocusable(message)) {
            focusedMessage = message
            chatState.focusedId = message.id
        }
    }

    private fun syncMessage(message: ChatItemMessage) {
        chatState.update(message)

        if ((focusedMessage == null || focusedMessage?.id == message.id) && isFocusable(message)) {
            focusedMessage = message
            chatState.focusedId = message.id
        }
    }

    /**
     * What a message must have to take the focus: the first complete one gets it, as before.
     */
    private fun isFocusable(message: ChatItemMessage): Boolean =
        message.id != null && message.text != null && message.user?.id != null

    fun enableTransparent(enable: Boolean) {
        isTransparent = enable
    }

    override fun onDestroyView() {
        super.onDestroyView()
        backupMessages = chatState.messages.toList()
    }

    override fun onDestroy() {
        super.onDestroy()

        val receiver = commentsReceiver
        val focused = focusedMessage
        if (receiver != null && focused != null) {
            receiver.onFinish(CommentsBackup(backupMessages, focused, currentGroup))
        }
    }

    companion object {
        @JvmStatic
        fun newInstance(commentsReceiver: CommentsReceiver, key: String): CommentsPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            return CommentsPreferenceDialogFragment().apply {
                arguments = args
                this.commentsReceiver = commentsReceiver
            }
        }
    }
}
