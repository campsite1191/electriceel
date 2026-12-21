package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup

import android.content.Context
import android.net.Uri
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.service.SidebarService
import com.campsite1191.cove.smartyoutubetv2.common.misc.CollaborationManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.SubscriptionsManager
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import java.util.Locale

class ChannelGroupMenuProvider(context: Context, idx: Int) : ContextMenuProvider(context, idx) {
    private val service = checkNotNull(ChannelGroupServiceWrapper.instance(context))

    override fun getTitleResId(): Int = R.string.add_to_subscriptions_group

    override fun onClicked(item: Video, callback: VideoMenuCallback?) {
        showGroupDialogAndFetchChannel(item, callback)
    }

    override fun isEnabled(item: Video?): Boolean =
        item != null && (item.channelId != null || item.videoId != null)

    override fun getMenuType(): Int = ContextMenuProvider.MENU_TYPE_VIDEO

    /**
     * The card's channel and its name are known, or found in the video's metadata: of a collaboration ("X and Y"), the name of
     * the channel of the id (see getChannelName). A channel card has its own name.
     */
    private fun showGroupDialogAndFetchChannel(item: Video, callback: VideoMenuCallback?) {
        if (item.hasChannel() && (item.videoId == null || getChannelName(item) != null)) {
            showGroupDialog(item, callback)
        } else {
            MessageHelpers.showMessage(context, R.string.wait_data_loading)

            MediaServiceManager.instance().loadMetadata(item, { metadata ->
                item.sync(metadata)
                showGroupDialog(item, callback)
            }, {
                // A collaboration's card has its channel: added under its name as it is, rather than not at all
                showGroupDialog(item, callback)
            }, null)
        }
    }

    /**
     * The groups of a channel card of the Channels section. The card has no channel id: one would make it open the channel
     * instead of its uploads (see TabMediaItem of MediaServiceCore). The id is found by the card's name among the subscribed
     * channels: loading its uploads would mark the channel as watched (see ChannelUploadsMenuPresenter.appendMarkAsWatched).
     */
    fun showGroupDialogForChannelsCard(card: Video?) {
        val cardVideo = card ?: return
        val title = cardVideo.title ?: return

        MessageHelpers.showMessage(context, R.string.wait_data_loading)

        RxHelper.execute(
            YouTubeServiceManager.instance().getContentService().getSubscribedChannelsWithIdsObserve(),
            { channels ->
                // The activity is gone (see ContextMenuProvider)
                val currentContext = context ?: return@execute

                val channelId = findChannelId(channels, title)

                if (channelId == null) {
                    MessageHelpers.showMessage(currentContext, R.string.subscription_group_channel_not_found)
                    return@execute
                }

                // Not the card: it stays one of the Channels section
                val channel = Video()
                channel.channelId = channelId
                channel.title = title
                channel.author = title
                channel.cardImageUrl = cardVideo.cardImageUrl
                showGroupDialog(channel, null)
            },
            { error -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) }
        )
    }

    /**
     * The id of the subscribed channel of the name, or null
     */
    private fun findChannelId(channels: MediaGroup?, title: String): String? {
        val items: List<MediaItem?> = channels?.mediaItems ?: return null

        for (item in items) {
            val channelId = item?.channelId
            if (channelId != null && title == item.title) {
                return channelId
            }
        }

        return null
    }

    /**
     * The channel of the card with its own name: the one of a collaboration's channels that has the id, not the "X and Y" of the card,
     * or the channels the group has would be known by a name no card of theirs has (see ChannelGroupServiceWrapper.containsChannel)
     */
    private fun createChannel(item: Video, channelId: String): ItemGroup.Item {
        val name = getChannelName(item)

        return service.createChannel(name ?: item.getAuthor(), item.cardImageUrl, channelId)
    }

    /**
     * The name of the card's channel, null when the card is of a collaboration and it's unknown which of its channels has the id
     */
    fun getChannelName(item: Video): String? {
        val channelId = item.channelId

        for (collaborator in item.collaborators) {
            val collaboratorTitle = collaborator.title
            if (channelId != null && channelId == collaborator.channelId && collaboratorTitle != null) {
                return collaboratorTitle
            }
        }

        val subscribedName = SubscriptionsManager.instance(context).getName(channelId)

        if (subscribedName != null) {
            return subscribedName
        }

        val author = item.getAuthor()

        if (CollaborationManager.isCandidate(author) &&
            CollaborationManager.instance(context).getCachedResult(author) != false
        ) {
            return null
        }

        return author
    }

    private fun showGroupDialog(item: Video?, callback: VideoMenuCallback?) {
        // The activity is gone after the metadata was loaded (see ContextMenuProvider)
        val currentContext = context ?: return
        val video = item ?: return
        val channelId = video.channelId ?: return

        val dialogPresenter = AppDialogPresenter.instance(currentContext)

        val groups = service.getChannelGroups()

        val options = ArrayList<OptionItem>()

        // Create new group or enter url. A button, the groups below it are checked.
        val editDialogTitle = currentContext.getString(R.string.new_subscriptions_group)
        val newGroup = UiOptionItem.from(editDialogTitle) { _ ->
            dialogPresenter.closeDialog()
            SimpleEditDialog.showName(currentContext, editDialogTitle, null) { newValue ->
                if (service.findChannelGroupByTitle(newValue) != null) {
                    false
                } else {
                    var value = newValue

                    if (Helpers.contains(value, "/") && !isUrl(value)) {
                        value = String.format("https://%s", value)
                    }

                    if (isUrl(value)) {
                        value = toLowerCaseScheme(value)
                        RxHelper.execute(
                            service.importGroupsObserve(Uri.parse(value)),
                            { groupsToPin -> pinGroups(groupsToPin) },
                            { error -> MessageHelpers.showLongMessage(currentContext, ErrorMessages.describe(error)) }
                        )
                    } else {
                        val group = service.createChannelGroup(
                            value,
                            null,
                            listOf(createChannel(video, channelId))
                        )
                        service.addChannelGroup(group)
                        BrowsePresenter.instance(currentContext).pinItem(Video.from(group))
                        MessageHelpers.showMessage(
                            currentContext,
                            currentContext.getString(R.string.pinned_to_sidebar)
                        )
                    }

                    true
                }
            }
        } ?: return

        newGroup.setMenu(true)
        options.add(newGroup)

        for (group in groups) {
            options.add(
                UiOptionItem.from(group.title, { optionItem ->
                    val presenter = BrowsePresenter.instance(currentContext)

                    if (optionItem.isSelected()) {
                        group.add(createChannel(video, channelId))
                    } else {
                        group.remove(channelId)
                        val data = presenter.currentSection?.getData()
                        if (callback != null && data is Video && Helpers.equals(data.channelGroupId, group.id)) {
                            callback.onItemAction(video, VideoMenuCallback.ACTION_REMOVE_AUTHOR)
                        }
                    }

                    if (!group.isEmpty()) {
                        service.addChannelGroup(group)

                        // Its grid gets the channels of now. One left out of the sidebar stays out (see Set-up sections).
                        if (SidebarService.instance(currentContext).isPinned(Video.from(group))) {
                            presenter.pinItem(Video.from(group))
                        }
                    } else {
                        service.removeChannelGroup(group)
                        presenter.unpinItem(Video.from(group))
                    }
                }, group.contains(channelId))
            )
        }

        dialogPresenter.appendCheckedCategory(currentContext.getString(getTitleResId()), options)
        dialogPresenter.showDialog(currentContext.getString(getTitleResId()))
    }

    private fun pinGroups(newGroups: List<ItemGroup>?) {
        if (newGroups.isNullOrEmpty()) {
            return
        }

        val currentContext = context ?: return

        for (group in newGroups) {
            BrowsePresenter.instance(currentContext).pinItem(Video.from(group))
        }

        MessageHelpers.showMessage(currentContext, currentContext.getString(R.string.pinned_to_sidebar))
    }

    private companion object {
        /**
         * A link to import groups from. The keyboard starts with a capital letter (see SimpleEditDialog.showName): "Https://..." too.
         * Not a name that starts with the word (e.g. "HTTP tips").
         */
        fun isUrl(value: String): Boolean =
            value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)

        fun toLowerCaseScheme(url: String): String {
            val schemeEnd = url.indexOf("://")

            return if (schemeEnd != -1) {
                url.substring(0, schemeEnd).lowercase(Locale.ROOT) + url.substring(schemeEnd)
            } else {
                url
            }
        }
    }
}
