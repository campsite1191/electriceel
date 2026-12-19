package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.ChatListState
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat.ChatMessageList
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernMaterialTheme

/**
 * The live chat beside the player: the newest messages first, the newest few kept.
 */
class LiveChatView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : FrameLayout(context, attrs, defStyle) {
    private val chatState = ChatListState()
    private val composeView = ComposeView(context)
    private var chatReceiver: ChatReceiver? = null

    init {
        isFocusable = false
        composeView.setContent {
            ModernMaterialTheme {
                ChatMessageList(chatState, modifier = Modifier.fillMaxSize())
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setChatReceiver(chatReceiver: ChatReceiver?) {
        this.chatReceiver?.setCallback(null)
        chatState.clear()
        this.chatReceiver = chatReceiver

        if (chatReceiver == null) {
            visibility = GONE
            return
        }

        alignChat()

        visibility = VISIBLE

        chatReceiver.setCallback { chatItem ->
            chatState.addToStart(ChatItemMessage.from(chatItem))

            // The newest kept: the rest scrolls away
            while (chatState.messages.size > MAX_MESSAGES) {
                chatState.messages.removeAt(chatState.messages.lastIndex)
            }
        }
    }

    private fun alignChat() {
        val parent = parent as? ViewGroup ?: return
        (parent.layoutParams as? LayoutParams)?.gravity = if (PlayerTweaksData.instance(context).isChatPlacedLeft) {
            Gravity.LEFT
        } else {
            Gravity.RIGHT
        }
    }

    private companion object {
        private const val MAX_MESSAGES = 20
    }
}
