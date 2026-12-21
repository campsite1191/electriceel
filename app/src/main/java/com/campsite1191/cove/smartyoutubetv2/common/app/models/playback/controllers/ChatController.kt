package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.LiveChatService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChatItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.ChatReceiverImpl
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.Disposable

class ChatController : BasePlayerController() {
    private lateinit var mChatService: LiveChatService
    private var mChatAction: Disposable? = null
    private var mLiveChatKey: String? = null

    override fun onInit() {
        mChatService = YouTubeServiceManager.instance().getLiveChatService()
    }

    /**
     * Another video: the chat key of the previous one is dropped, or the chat button opened its chat while this one's metadata loaded
     */
    override fun onNewVideo(item: Video?) {
        if (item != null && item != getVideo()) {
            mLiveChatKey = null
        }
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        val player = getPlayer() ?: return

        mLiveChatKey = metadata?.liveChatKey

        if (mLiveChatKey != null) {
            player.setButtonState(R.id.action_chat, if (getPlayerData().isLiveChatEnabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        }

        if (getPlayerData().isLiveChatEnabled) {
            openLiveChat()
        }
    }

    private fun openLiveChat() {
        disposeActions()

        val liveChatKey = mLiveChatKey ?: return
        val player = getPlayer() ?: return

        val chatReceiver: ChatReceiver = ChatReceiverImpl()
        player.setChatReceiver(chatReceiver)

        mChatAction = mChatService.openLiveChatObserve(liveChatKey)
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
            if (mLiveChatKey != null) {
                enableLiveChat(buttonState != PlayerUI.BUTTON_ON)
            }
        }
    }

    override fun onButtonLongClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_chat) {
            val context = getContext() ?: return
            val chatCategoryTitle = context.getString(R.string.open_chat)

            val settingsPresenter = AppDialogPresenter.instance(context)

            val options = ArrayList<OptionItem>()

            options.add(
                UiOptionItem.from(
                    context.getString(R.string.option_disabled),
                    {
                        enableLiveChat(false)
                        settingsPresenter.closeDialog()
                    },
                    !getPlayerData().isLiveChatEnabled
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
                    getPlayerData().isLiveChatEnabled && isChatPlacedLeft()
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
                    getPlayerData().isLiveChatEnabled && !isChatPlacedLeft()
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
        if (RxHelper.isAnyActionRunning(mChatAction)) {
            RxHelper.disposeActions(mChatAction)
            getPlayer()?.setChatReceiver(null)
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
        getPlayerData().setLiveChatEnabled(enabled)

        if (mLiveChatKey != null) {
            getPlayer()?.setButtonState(R.id.action_chat, if (enabled) PlayerUI.BUTTON_ON else PlayerUI.BUTTON_OFF)
        }
    }

    private fun placeChatLeft(left: Boolean) {
        if (mLiveChatKey != null) {
            getPlayerTweaksData().setChatPlacedLeft(left)
        } else {
            getPlayerTweaksData().setCommentsPlacedLeft(left)
        }
    }

    private fun isChatPlacedLeft(): Boolean =
        if (mLiveChatKey != null) getPlayerTweaksData().isChatPlacedLeft else getPlayerTweaksData().isCommentsPlacedLeft

    companion object {
        private val TAG = ChatController::class.java.simpleName

        /**
         * NOTE: Don't remove duplicates! They contain different chars.
         */
        private val BLACK_LIST = arrayOf(". XYZ", ". ХYZ", "⠄XYZ", "⠄ХYZ", "Ricardo Merlino", "⠄СОM", ".COM", ".СОM", ". COM")
    }
}
