package com.campsite1191.cove.presenter.dialogs.menu

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.manager.ChannelUploadsResolver
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.dialogs.CollaboratorsPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupMenuProvider
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job

@Singleton
class ChannelUploadsMenuPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val itemManager: MediaItemService,
    private val dialogPresenter: AppDialogPresenter,
    override val serviceManager: MediaServiceManager,
    private val collaboratorsPresenter: CollaboratorsPresenter
) : BaseMenuPresenter(context) {
    private var unsubscribeAction: Job? = null
    private var video: Video? = null
    private var callback: VideoMenuCallback? = null

    override val videoProp: Video? get() = video

    override val dialogPresenterValue: AppDialogPresenter get() = dialogPresenter

    override val callbackValue: VideoMenuCallback? get() = callback

    fun showMenu(video: Video?, callback: VideoMenuCallback?) {
        this.callback = callback
        showMenu(video)
    }

    fun showMenu(video: Video?) {
        if (video == null || !video.belongsToChannelUploads()) {
            return
        }

        this.video = video

        Coroutines.disposeActions(unsubscribeAction)

        prepareAndShowDialog()
    }

    private fun prepareAndShowDialog() {
        // Doesn't need this since this is the main action.
        // appendOpenChannelUploadsButton();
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
                ChannelEntryPoint.from(context).openChannel(video)
            }
        )
    }

    private fun appendUnsubscribeButton() {
        val video = video ?: return

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.unsubscribe_from_channel)) {
                // The card has the channel's name alone, its uploads have the collaborations it's in: their channels are picked from,
                // as in the player's Collaborators panel (see CollaboratorsPresenter)
                ChannelUploadsResolver.resolveChannels(
                    context,
                    video,
                    object : ChannelUploadsResolver.Callback {
                        override fun onChannelId(channelId: String?) {
                            unsubscribe(video, channelId)
                        }

                        override fun onCollaborators(collaborators: List<Video>) {
                            collaboratorsPresenter.also { it.context = requireContext() }.pickChannel(
                                collaborators,
                                requireContext().getString(R.string.unsubscribe_from_channel)
                            ) { channel ->
                                unsubscribe(ChannelUploadsResolver.findCard(video, channel), channel.channelId)
                            }
                        }
                    }
                )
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

        for (provider in ContextMenuManager(requireContext()).providersValue) {
            if (provider is ChannelGroupMenuProvider &&
                MainUIDataEntryPoint.from(context).isMenuItemEnabled(menuValue, provider.id)
            ) {
                dialogPresenter.appendSingleButton(
                    UiOptionItem.from(requireContext().getString(provider.titleResId)) {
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

        Coroutines.disposeActions(unsubscribeAction)
        unsubscribeAction = Coroutines.execute(itemManager.unsubscribeObserve(channelId))
        SubscriptionsEntryPoint.from(context).onSubscriptionChanged(channelId, null, false)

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
}
