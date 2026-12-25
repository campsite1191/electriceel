package com.campsite1191.cove.ui.widgets.chat

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.playback.models.ui.ChatReceiver
import com.campsite1191.cove.ui.modern.chat.ChatListState
import com.campsite1191.cove.ui.modern.chat.ChatMessageList
import com.campsite1191.cove.ui.modern.compose.CoveTheme

/**
 * The live chat beside the player: the newest messages first, the newest few kept.
 */
class LiveChatView(
    context: Context,
    attrs: AttributeSet?,
    defStyle: Int
) : FrameLayout(context, attrs, defStyle) {
    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context) : this(context, null, 0)

    private val chatState = ChatListState()
    private val composeView = ComposeView(context)
    private var chatReceiver: ChatReceiver? = null

    init {
        isFocusable = false
        composeView.setContent {
            CoveTheme {
                ChatMessageList(chatState, modifier = Modifier.fillMaxSize())
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun updateChatReceiver(chatReceiver: ChatReceiver?) {
        this.chatReceiver?.updateCallback(null)
        chatState.clear()
        this.chatReceiver = chatReceiver

        if (chatReceiver == null) {
            visibility = GONE
            return
        }

        alignChat()

        visibility = VISIBLE

        chatReceiver.updateCallback { chatItem ->
            chatState.addToStart(ChatItemMessage.from(chatItem))

            // The newest kept: the rest scrolls away
            while (chatState.messages.size > MAX_MESSAGES) {
                chatState.messages.removeAt(chatState.messages.lastIndex)
            }
        }
    }

    private fun alignChat() {
        val parent = parent as? ViewGroup ?: return
        (parent.layoutParams as? LayoutParams)?.gravity = if (PlayerTweaksDataEntryPoint.from(context).isChatPlacedLeft) {
            Gravity.LEFT
        } else {
            Gravity.RIGHT
        }
    }

    private companion object {
        private const val MAX_MESSAGES = 20
    }
}
