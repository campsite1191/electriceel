package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu

import android.content.Context
import com.campsite1191.cove.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.mediaserviceinterfaces.ServiceManager
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.CollaboratorsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.misc.ChannelUploadsResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.SubscriptionsManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.Disposable

class ChannelUploadsMenuPresenter private constructor(context: Context) : BaseMenuPresenter(context) {
    private val itemManager: MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
    private val dialogPresenter: AppDialogPresenter = AppDialogPresenter.instance(context)
    private val serviceManager: MediaServiceManager = MediaServiceManager.instance()
    private var unsubscribeAction: Disposable? = null
    private var video: Video? = null
    private var callback: VideoMenuCallback? = null

    override fun getVideo(): Video? = video

    override fun getDialogPresenter(): AppDialogPresenter = dialogPresenter

    override fun getCallback(): VideoMenuCallback? = callback

    fun showMenu(video: Video?, callback: VideoMenuCallback?) {
        this.callback = callback
        showMenu(video)
    }

    fun showMenu(video: Video?) {
        if (video == null || !video.belongsToChannelUploads()) {
            return
        }

        this.video = video

        RxHelper.disposeActions(unsubscribeAction)

        prepareAndShowDialog()
    }

    private fun prepareAndShowDialog() {
        // Doesn't need this since this is the main action.
        //appendOpenChannelUploadsButton();
        appendOpenChannelButton()
        appendUnsubscribeButton()
        appendMarkAsWatched()
        appendSubscriptionGroupButton()
        appendTogglePinVideoToSidebarButton()
        appendToggleHomeRowButton()

        dialogPresenter.showDialog(video?.title)
    }

    private fun appendOpenChannelButton() {
        val video = video ?: return

        if (!ChannelPresenter.canOpenChannel(video)) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.open_channel)) {
                ChannelPresenter.instance(context).openChannel(video)
            }
        )
    }

    private fun appendUnsubscribeButton() {
        val video = video ?: return

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.unsubscribe_from_channel)) {
                // The card has the channel's name alone, its uploads have the collaborations it's in: their channels are picked from,
                // as in the player's Collaborators panel (see CollaboratorsPresenter)
                ChannelUploadsResolver.resolveChannels(context, video, object : ChannelUploadsResolver.Callback {
                    override fun onChannelId(channelId: String?) {
                        unsubscribe(video, channelId)
                    }

                    override fun onCollaborators(collaborators: List<Video>) {
                        CollaboratorsPresenter.instance(context).pickChannel(
                            collaborators,
                            requireContext().getString(R.string.unsubscribe_from_channel)
                        ) { channel ->
                            unsubscribe(ChannelUploadsResolver.findCard(video, channel), channel.channelId)
                        }
                    }
                })
            }
        )
    }

    private fun appendMarkAsWatched() {
        val video = video ?: return

        if (!video.hasNewContent) {
            return
        }

        val contentAlreadyLoaded = video.groupPosition == 0

        if (contentAlreadyLoaded) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.mark_channel_as_watched)) {
                serviceManager.loadChannelUploads(video) { }
                MessageHelpers.showMessage(context, R.string.channel_marked_as_watched)
            }
        )
    }

    /**
     * Add/Remove from subscription group, as in the menu of a video. On while it's on in that menu.
     */
    private fun appendSubscriptionGroupButton() {
        val video = video ?: return

        if (video.title == null) {
            return
        }

        for (provider in ContextMenuManager(requireContext()).getProviders()) {
            if (provider is ChannelGroupMenuProvider &&
                MainUIData.instance(context).isMenuItemEnabled(getMenu(), provider.id)
            ) {
                dialogPresenter.appendSingleButton(
                    UiOptionItem.from(requireContext().getString(provider.getTitleResId())) {
                        provider.showGroupDialogForChannelsCard(video)
                    }
                )
            }
        }
    }

    /**
     * @param card the channel's card, its row goes; null when the channel has none (e.g. another channel of a collaboration)
     */
    private fun unsubscribe(card: Video?, channelId: String?) {
        if (channelId == null) {
            return
        }

        RxHelper.disposeActions(unsubscribeAction)
        unsubscribeAction = RxHelper.execute(itemManager.unsubscribeObserve(channelId))
        SubscriptionsManager.instance(context).onSubscriptionChanged(channelId, null, false)

        val callback = callback
        if (callback != null && card != null) {
            dialogPresenter.closeDialog()
            callback.onItemAction(card, VideoMenuCallback.ACTION_UNSUBSCRIBE)
        } else {
            if (callback != null) {
                dialogPresenter.closeDialog()
            }

            MessageHelpers.showMessage(context, R.string.unsubscribed_from_channel)
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        @JvmStatic
        fun instance(context: Context): ChannelUploadsMenuPresenter = ChannelUploadsMenuPresenter(context)
    }
}
