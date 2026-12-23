package com.campsite1191.cove.presenter.dialogs

import android.content.Context
import android.text.TextUtils
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.BlockedChannelData
import com.campsite1191.cove.manager.BlockedChannelManager
import com.campsite1191.cove.manager.SubscriptionsManager
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.ui.OptionCallback
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * The channels of a collaboration (see Video.collaborators), as YouTube's Collaborators panel: a row per channel with its avatar,
 * handle and subscribers, and a line telling whether it's subscribed to or blocked. A row opens the channel's own list: open the channel, subscribe
 * or unsubscribe, block or unblock it. After a change the panel is shown again, the channel's row focused.
 */
@Singleton
class CollaboratorsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val dialogPresenter: AppDialogPresenter,
    private val mediaItemService: MediaItemService,
    private val blockedChannelManager: BlockedChannelManager,
    private val blockedChannelData: BlockedChannelData,
    private val subscriptionsManager: SubscriptionsManager,
    // Lazy: the browse presenter holds the video menu presenter, which holds this one
    private val browsePresenter: Provider<BrowsePresenter>
) : BasePresenter<Void>(context) {

    fun interface ChannelCallback {
        fun onChannel(channel: Video)
    }

    interface Listener {
        /**
         * The panel is closed first
         */
        fun onOpenChannel(channel: Video)

        /**
         * Its isSubscribed tells the new state
         */
        fun onSubscriptionChanged(channel: Video)
    }

    /**
     * @param collaborators the channels, as channel items (see Video.from(Collaborator))
     */
    fun show(collaborators: List<Video>, listener: Listener) {
        show(collaborators, listener, null)
    }

    /**
     * @param focused the channel whose row has the focus: the panel takes the place of the lists shown, after a change in them
     */
    private fun show(collaborators: List<Video>, listener: Listener, focused: Video?) {
        var focusedItem: OptionItem? = null

        for (channel in collaborators) {
            val item = createRow(channel) { showChannel(collaborators, channel, listener) }
            dialogPresenter.appendSingleButton(item)

            if (channel === focused) {
                focusedItem = item
            }
        }

        val itemToFocus = focusedItem
        if (itemToFocus != null) {
            dialogPresenter.setFocusedItem(itemToFocus)
            dialogPresenter.enableReplace(true)
        }

        dialogPresenter.showDialog(requireContext().getString(R.string.collaborators))
    }

    /**
     * The channels as the panel's rows, under the title: picking one calls back (e.g. Block the channel of a video's menu, see
     * VideoMenuPresenter). Over the lists shown.
     */
    fun pickChannel(collaborators: List<Video>, title: CharSequence, onPicked: ChannelCallback) {
        for (channel in collaborators) {
            dialogPresenter.appendSingleButton(createRow(channel) { onPicked.onChannel(channel) })
        }

        dialogPresenter.showDialog(title)
    }

    private fun createRow(channel: Video, onSelect: OptionCallback): OptionItem {
        val item = UiOptionItem.from(channel.displayAuthor(), getSummary(channel), onSelect)
        item.setIconUrl(channel.cardImageUrl)
        return item
    }

    private fun showChannel(collaborators: List<Video>, channel: Video, listener: Listener) {
        val context = requireContext()
        val isBlocked = blockedChannelManager.isBlocked(channel)

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(context.getString(R.string.open_channel)) {
                dialogPresenter.closeDialog()
                listener.onOpenChannel(channel)
            }
        )
        dialogPresenter.appendSingleButton(
            UiOptionItem.from(
                context.getString(if (channel.isSubscribed) R.string.unsubscribe_from_channel else R.string.subscribe_to_channel)
            ) {
                toggleSubscribe(channel)
                listener.onSubscriptionChanged(channel)
                show(collaborators, listener, channel)
            }
        )
        dialogPresenter.appendSingleButton(
            UiOptionItem.from(
                context.getString(if (isBlocked) R.string.dialog_unblock_channel else R.string.dialog_block_channel)
            ) {
                toggleBlock(channel, isBlocked)
                show(collaborators, listener, channel)
            }
        )

        dialogPresenter.showDialog(channel.displayAuthor())
    }

    /**
     * E.g. "@handle • 286K subscribers" over "Subscribed • Channel blocked". The second line is always there (the player's Subscribe
     * button says "Unsubscribed" too), so a row keeps its height when the channel is subscribed to or blocked from it.
     */
    private fun getSummary(channel: Video): CharSequence? {
        val context = requireContext()
        val channelInfo = YouTubeHelper.createInfo(channel.channelHandle, channel.subscriberCount)
        val status = YouTubeHelper.createInfo(
            context.getString(if (channel.isSubscribed) R.string.subscribed_to_channel else R.string.unsubscribed_from_channel),
            if (blockedChannelManager.isBlocked(channel)) context.getString(R.string.channel_blocked) else null
        )

        return if (channelInfo != null) TextUtils.concat(channelInfo, "\n", status) else status
    }

    /**
     * As the video's menu does it (see VideoMenuPresenter.toggleSubscribe)
     */
    private fun toggleSubscribe(channel: Video) {
        val observable: Flow<Unit> = if (channel.isSubscribed) {
            mediaItemService.unsubscribeObserve(channel.channelId)
        } else {
            mediaItemService.subscribeObserve(channel.channelId)
        }

        Coroutines.execute(observable)

        channel.isSubscribed = !channel.isSubscribed
        subscriptionsManager.onSubscriptionChanged(
            channel.channelId,
            channel.displayAuthor(),
            channel.isSubscribed
        )

        MessageHelpers.showMessage(
            context,
            if (channel.isSubscribed) R.string.subscribed_to_channel else R.string.unsubscribed_from_channel
        )
    }

    /**
     * As the video's menu does it (see VideoMenuPresenter.appendBlockChannelButton): by the channel's id, so the collaborations it's in
     * go too (see BlockedChannelManager.isBlocked)
     */
    private fun toggleBlock(channel: Video, isBlocked: Boolean) {
        val data = blockedChannelData

        if (isBlocked) {
            blockedChannelManager.unblock(channel)
            MessageHelpers.showMessage(context, R.string.channel_unblocked)
        } else {
            blockedChannelManager.block(channel)
            MessageHelpers.showMessage(context, R.string.channel_blocked)
        }

        if (data.getChannelCount() == 1) { // show on add first channel
            browsePresenter.get().also { it.context = requireContext() }
                .enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, true)
        } else if (data.isEmpty) { // hide on remove all
            browsePresenter.get().also { it.context = requireContext() }
                .enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, false)
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }
}
