package com.campsite1191.cove.playback.models.controllers

import android.util.Log
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.LiveChatService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.manager.PlayerUI
import com.campsite1191.cove.playback.models.ui.ChatReceiver
import com.campsite1191.cove.playback.models.ui.ChatReceiverImpl
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import kotlinx.coroutines.Job
import kotlin.properties.Delegates

class ChatController : BasePlayerController() {
    private var chatService: LiveChatService by Delegates.notNull()
    private var chatAction: Job? = null
    private var liveChatKeyValue: String? = null

    override fun onInit() {
        chatService = YouTubeServiceManager.instance.liveChatService
    }

    /**
     * Another video: the chat key of the previous one is dropped, or the chat button opened its chat while this one's metadata loaded
     */
    override fun onNewVideo(item: Video?) {
        if (item != null && item != videoProp) {
            liveChatKeyValue = null
        }
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        val player = playerProp ?: return

        liveChatKeyValue = metadata?.liveChatKey

        if (liveChatKeyValue != null) {
            player.setButtonState(R.id.action_chat, if (playerData.isLiveChatEnabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        }

        if (playerData.isLiveChatEnabled) {
            openLiveChat()
        }
    }

    private fun openLiveChat() {
        disposeActions()

        val liveChatKey = liveChatKeyValue ?: return
        val player = playerProp ?: return

        val chatReceiver: ChatReceiver = ChatReceiverImpl()
        player.updateChatReceiver(chatReceiver)

        chatAction = chatService.openLiveChatObserve(liveChatKey)
            .subscribe(
                { chatItem ->
                    Log.d(TAG, chatItem.message ?: "null")
                    if (checkItem(chatItem)) {
                        chatReceiver.addChatItem(chatItem)
                    }
                },
                { error ->
                    Log.e(TAG, error.message ?: "null")
                    error.printStackTrace()
                },
                { Log.e(TAG, "Live chat session has been closed") }
            )
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_chat) {
            if (liveChatKeyValue != null) {
                enableLiveChat(buttonState != PlayerUI.BUTTON_ON)
            }
        }
    }

    override fun onButtonLongClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_chat) {
            val context = contextValue ?: return
            val chatCategoryTitle = context.getString(R.string.open_chat)

            val settingsPresenter = AppDialogEntryPoint.from(context)

            val options = ArrayList<OptionItem>()

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.option_disabled),
                    {
                        enableLiveChat(false)
                        settingsPresenter.closeDialog()
                    },
                    !playerData.isLiveChatEnabled
                )
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.chat_left),
                    {
                        placeChatLeft(true)
                        enableLiveChat(true)
                        settingsPresenter.closeDialog()
                    },
                    playerData.isLiveChatEnabled && isChatPlacedLeft()
                )
            )

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.chat_right),
                    {
                        placeChatLeft(false)
                        enableLiveChat(true)
                        settingsPresenter.closeDialog()
                    },
                    playerData.isLiveChatEnabled && !isChatPlacedLeft()
                )
            )

            settingsPresenter.appendRadioCategory(chatCategoryTitle, options)

            settingsPresenter.showDialog(chatCategoryTitle)
        }
    }

    override fun onEngineReleased() {
        disposeActions()
    }

    override fun onFinish() {
        disposeActions()
    }

    private fun disposeActions() {
        if (Coroutines.isAnyActionRunning(chatAction)) {
            Coroutines.disposeActions(chatAction)
            playerProp?.updateChatReceiver(null)
        }
    }

    private fun checkItem(chatItem: ChatItem?): Boolean {
        val authorName = chatItem?.authorName ?: return false

        for (spammer in BLACK_LIST) {
            if (authorName.lowercase().contains(spammer.lowercase())) {
                return false
            }
        }

        return true
    }

    private fun enableLiveChat(enabled: Boolean) {
        if (enabled) {
            openLiveChat()
        } else {
            disposeActions()
        }
        playerData.isLiveChatEnabled = enabled

        if (liveChatKeyValue != null) {
            playerProp?.setButtonState(R.id.action_chat, if (enabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        }
    }

    private fun placeChatLeft(left: Boolean) {
        if (liveChatKeyValue != null) {
            playerTweaksData.isChatPlacedLeft = left
        } else {
            playerTweaksData.isCommentsPlacedLeft = left
        }
    }

    private fun isChatPlacedLeft(): Boolean = if (liveChatKeyValue != null) playerTweaksData.isChatPlacedLeft else playerTweaksData.isCommentsPlacedLeft

    companion object {
        private val TAG = ChatController::class.java.simpleName

        /**
         * NOTE: Don't remove duplicates! They contain different chars.
         */
        private val BLACK_LIST = arrayOf(". XYZ", ". ХYZ", "⠄XYZ", "⠄ХYZ", "Ricardo Merlino", "⠄СОM", ".COM", ".СОM", ". COM")
    }
}
