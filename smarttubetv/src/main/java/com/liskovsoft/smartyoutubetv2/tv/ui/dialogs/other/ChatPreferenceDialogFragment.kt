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
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.ChatListState
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.createChatListState
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.setChatListContent
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.ChatItemMessage
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

class ChatPreferenceDialogFragment : LeanbackPreferenceDialogFragment() {
    private var isTransparent = false
    private var chatReceiver: ChatReceiver? = null
    private var dialogTitle: CharSequence? = null
    private val chatState = ChatListState()
    private val listState = createChatListState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            dialogTitle = (preference as DialogPreference).dialogTitle
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.chat_preference_fragment, container, false)

        val title = dialogTitle
        if (!TextUtils.isEmpty(title)) {
            view.findViewById<TextView>(R.id.decor_title).text = title
        }

        val messagesList = view.findViewById<ComposeView>(R.id.messagesList)
        // The dialog's view tree has no owners of its own (a platform fragment): Compose takes the activity's
        val host = activity
        if (host is LifecycleOwner) {
            messagesList.setViewTreeLifecycleOwner(host)
        }
        if (host is SavedStateRegistryOwner) {
            messagesList.setViewTreeSavedStateRegistryOwner(host)
        }
        messagesList.setChatListContent(chatState, listState, {}, {}, {})

        chatReceiver?.setCallback { chatItem -> chatState.addToStart(ChatItemMessage.from(chatItem)) }

        if (isTransparent) {
            ViewUtil.enableTransparentDialog(activity, view)
        }

        return view
    }

    fun enableTransparent(enable: Boolean) {
        isTransparent = enable
    }

    companion object {
        @JvmStatic
        fun newInstance(chatReceiver: ChatReceiver?, key: String): ChatPreferenceDialogFragment {
            val args = Bundle(1)
            args.putString(ARG_KEY, key)

            return ChatPreferenceDialogFragment().apply {
                arguments = args
                this.chatReceiver = chatReceiver
            }
        }
    }
}
