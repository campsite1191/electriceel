package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SimpleMediaItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.WatchLaterManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.media.youtubeapi.playlist.LocalPlaylistException
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistMergeResult
import com.campsite1191.cove.media.youtubeapi.service.YouTubeMediaItemService
import io.reactivex.Observable

abstract class BaseMenuPresenter(context: Context) : BasePresenter<Void>(context) {
    private val serviceManager: MediaServiceManager = MediaServiceManager.instance()
    private var isPinToSidebarEnabled = false
    private var isSaveRemovePlaylistEnabled = false
    private var isCreatePlaylistEnabled = false
    private var isCreateLocalPlaylistEnabled = false
    private var isAccountSelectionEnabled = false
    private var isAddToNewPlaylistEnabled = false
    private var isToggleHistoryEnabled = false
    private var isClearHistoryEnabled = false
    private var isRenamePlaylistEnabled = false
    private var isCopyPlaylistToYouTubeEnabled = false
    private var isMergePlaylistEnabled = false
    private var isAddToHomeRowsEnabled = false

    init {
        updateEnabledMenuItems()
    }

    protected abstract fun getVideo(): Video?

    protected open fun getSection(): BrowseSection? = null

    /**
     * The menu whose items are shown (see MainUIData.MENU_VIDEOS...)
     */
    protected open fun getMenu(): Int = MainUIData.MENU_VIDEOS

    protected abstract fun getDialogPresenter(): AppDialogPresenter

    protected abstract fun getCallback(): VideoMenuCallback?

    fun closeDialog() {
        getDialogPresenter().closeDialog()
        MessageHelpers.cancelToasts()
    }

    protected fun appendTogglePinVideoToSidebarButton() {
        if (!isPinToSidebarEnabled) {
            return
        }

        val original = getVideo() ?: return

        if (!original.hasPlaylist() && !original.hasVideo() && !original.hasReloadPageKey() && !original.hasChannel()) {
            return
        }

        val isPlaylist = original.hasPlaylist() || original.isPlaylistAsChannel() ||
            (original.hasNestedItems() && original.belongsToUserPlaylists())
        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(if (isPlaylist) R.string.pin_playlist else R.string.pin_channel)
            ) {
                if (original.hasPlaylist()) {
                    createPinnedPlaylist(original)?.let { togglePinToSidebar(it) }
                } else if (original.hasVideo()) {
                    pinChannelOfVideo(original)
                } else {
                    createPinnedChannel(original)?.let { togglePinToSidebar(it) }
                }
            }
        )

        // A video of a playlist (e.g. of the Playlists section): its channel too. Not a card of a whole playlist or a mix: its
        // video is the first one, whose channel isn't the playlist's.
        if (original.hasPlaylist() && original.hasVideo() && original.itemType != MediaItem.TYPE_PLAYLIST) {
            getDialogPresenter().appendSingleButton(
                UiOptionItem.from(requireContext().getString(R.string.pin_channel)) { pinChannelOfVideo(original) }
            )
        }
    }

    /**
     * The channel of the video: a card may not name it, its metadata does
     */
    private fun pinChannelOfVideo(original: Video) {
        MessageHelpers.showMessage(context, R.string.wait_data_loading)

        serviceManager.loadMetadata(
            original,
            { metadata ->
                val video = Video.from(original)
                video.sync(metadata)
                val section = createPinnedChannelOfVideo(video)

                if (section != null) {
                    togglePinToSidebar(section)
                }
            },
            { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) },
            null
        )
    }

    private fun togglePinToSidebar(section: Video) {
        val presenter = BrowsePresenter.instance(context)

        // Toggle between pin/unpin while dialog is opened
        val isItemPinned = presenter.isItemPinned(section)

        if (isItemPinned && section.getGroup() == null) { // allow deletion only from the Sidebar
            presenter.unpinItem(section)
            MessageHelpers.showMessage(context, context?.getString(R.string.unpinned_from_sidebar))
        } else {
            presenter.pinItem(section)
            section.setGroup(null)
            MessageHelpers.showMessage(context, context?.getString(R.string.pinned_to_sidebar))
        }
    }

    /**
     * The channel of the card (a channel, or a video of it) as a row of Home of its uploads, for the current account
     * (see HomeRowsData). Not a playlist: its channel is the playlist ("VL" + its id).
     */
    protected fun appendToggleHomeRowButton() {
        if (!isAddToHomeRowsEnabled) {
            return
        }

        val original = getVideo() ?: return

        if (original.isChapter || original.isPlaylistAsChannel() || original.channelGroupId != null ||
            (!original.hasVideo() && !original.isChannel())
        ) {
            return
        }

        val data = HomeRowsData.instance(context)
        // A card of the row of its channel in Home
        val rowChannelId =
            if (!original.hasChannel()) BrowsePresenter.instance(context).findAddedHomeRowChannelId(original) else null
        // It does what it says: a card that doesn't name its channel adds it, the channel is known once it's pressed
        val isAdded = data.isChannelAdded(rowChannelId ?: original.channelId)

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(if (isAdded) R.string.remove_channel_from_home else R.string.add_channel_to_home)
            ) {
                val title = if (original.isChannel()) original.title else original.getAuthor()

                if (rowChannelId != null) {
                    setHomeRow(rowChannelId, title, !isAdded)
                    return@from
                }

                // A video whose card doesn't name its channel gets it from its metadata
                if (original.hasChannel() && (title != null || !original.hasVideo())) {
                    setHomeRow(original.channelId, title, !isAdded)
                    return@from
                }

                MessageHelpers.showMessage(context, R.string.wait_data_loading)

                serviceManager.loadMetadata(
                    original,
                    { metadata ->
                        val video = Video.from(original)
                        video.sync(metadata)
                        setHomeRow(video.channelId, video.getAuthor(), !isAdded)
                    }
                )
            }
        )
    }

    /**
     * Subscriptions, or a channel added to the sidebar, as a row of Home (see HomeRowsData)
     */
    protected fun appendToggleSectionHomeRowButton() {
        if (!isAddToHomeRowsEnabled) {
            return
        }

        val section = getSection() ?: return
        val channel = getVideo()
        val data = HomeRowsData.instance(context)
        val isAdded: Boolean

        if (section.id == MediaGroup.TYPE_SUBSCRIPTIONS && channel == null) {
            isAdded = data.isSubscriptionsAdded()
        } else if (channel != null && channel.isChannel() && !channel.isPlaylistAsChannel() && channel.channelGroupId == null) {
            isAdded = data.isChannelAdded(channel.channelId)
        } else {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(if (isAdded) R.string.remove_from_home_rows else R.string.add_to_home_rows)
            ) {
                if (channel == null) {
                    data.setSubscriptionsAdded(!isAdded)
                    onHomeRowToggled(!isAdded)
                } else {
                    setHomeRow(channel.channelId, channel.title, !isAdded)
                }
            }
        )
    }

    private fun setHomeRow(channelId: String?, title: String?, add: Boolean) {
        if (channelId == null) {
            return
        }

        val data = HomeRowsData.instance(context)

        if (add) {
            data.addChannel(channelId, title)
        } else {
            data.removeChannel(channelId)
        }

        onHomeRowToggled(add)
    }

    private fun onHomeRowToggled(isAdded: Boolean) {
        closeDialog()
        MessageHelpers.showMessage(context, if (isAdded) R.string.added_to_home_rows else R.string.removed_from_home_rows)
        BrowsePresenter.instance(context).updateHomeRows()
    }

    /**
     * A card is the playlist itself. A video in it is named after the playlist, as when it's added to the sidebar.
     */

    protected fun appendUnpinVideoFromSidebarButton() {
        if (!isPinToSidebarEnabled) {
            return
        }

        val video = getVideo() ?: return

        if (!video.hasPlaylist() && !video.hasReloadPageKey() && !video.hasChannel()) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.unpin_from_sidebar)) {
                togglePinToSidebar(video)
                closeDialog()
            }
        )
    }

    protected fun appendUnpinSectionFromSidebarButton() {
        if (!isPinToSidebarEnabled) {
            return
        }

        val section = getSection()

        if (section == null || section.id == MediaGroup.TYPE_SETTINGS || getVideo() != null) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.unpin_from_sidebar)) {
                BrowsePresenter.instance(context).enableSection(section.id, false)
                closeDialog()
            }
        )
    }

    protected fun appendAccountSelectionButton() {
        if (!isAccountSelectionEnabled) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.dialog_account_list)) {
                AccountSelectionPresenter.instance(requireContext()).show(true)
            }
        )
    }

    protected fun appendSaveRemovePlaylistButton() {
        if (!isSaveRemovePlaylistEnabled) {
            return
        }

        val original = getVideo() ?: return

        if (!original.hasPlaylist() && !original.isPlaylistAsChannel() && !original.belongsToUserPlaylists()) {
            return
        }

        if (original.belongsToUserPlaylists() && isBuiltInPlaylist(original)) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(
                requireContext().getString(if (original.belongsToUserPlaylists()) R.string.delete_playlist else R.string.save_playlist)
            ) {
                if (original.hasPlaylist()) {
                    syncToggleSaveRemovePlaylist(original, null)
                } else if (original.belongsToUserPlaylists()) {
                    // NOTE: Can't get empty playlist id. Empty playlist doesn't contain videos.
                    serviceManager.loadChannelUploads(
                        original,
                        { mediaGroup ->
                            val playlistId = getFirstPlaylistId(mediaGroup)

                            if (playlistId != null) {
                                syncToggleSaveRemovePlaylist(original, playlistId)
                            } else {
                                // Empty playlist fix. Get 'add to playlist' infos
                                serviceManager.getPlaylistInfos { playlistInfos ->
                                    val infos = Helpers.filter(playlistInfos) { value ->
                                        Helpers.equals(value.title, original.title)
                                    }

                                    var playlistId2: String? = null

                                    // Multiple playlists may share same name
                                    if (infos != null && infos.size == 1) {
                                        playlistId2 = infos[0].playlistId
                                    }

                                    syncToggleSaveRemovePlaylist(original, playlistId2)
                                }
                            }
                        }
                    )
                } else {
                    serviceManager.loadChannelPlaylist(
                        original,
                        { mediaGroup -> syncToggleSaveRemovePlaylist(original, getFirstPlaylistId(mediaGroup)) }
                    )
                }
            }
        )
    }

    private fun syncToggleSaveRemovePlaylist(original: Video, playlistId: String?) {
        val video = Video.from(original)

        // Need correct playlist title to further comparison (decide whether save or remove)
        if (original.getGroup() != null && original.belongsToSamePlaylistGroup()) {
            video.title = original.getGroup()?.getTitle()
        }

        if (!original.hasPlaylist() && playlistId != null) {
            video.playlistId = playlistId
        }

        toggleSaveRemovePlaylist(video)
    }

    private fun toggleSaveRemovePlaylist(video: Video) {
        serviceManager.loadPlaylists(video) { group ->
            val items = group?.mediaItems ?: return@loadPlaylists

            var isSaved = false

            for (playlist in items) {
                if (playlist != null && (playlist.title ?: "").contains(video.title ?: "")) {
                    isSaved = true
                    break
                }
            }

            if (isSaved && video.belongsToUserPlaylists()) { // allow deletion only from the Playlists section
                if (video.playlistId == null) {
                    MessageHelpers.showMessage(context, R.string.cant_delete_empty_playlist)
                } else {
                    AppDialogUtil.showConfirmationDialog(
                        requireContext(),
                        requireContext().getString(R.string.delete_playlist_fmt, video.title)
                    ) {
                        removePlaylist(video)
                        closeDialog()
                    }
                }
            } else {
                savePlaylist(video)
            }
        }
    }

    private fun removePlaylist(video: Video) {
        val manager = YouTubeMediaItemService.instance()
        val action = manager.removePlaylistObserve(video.playlistId)
        RxHelper.execute(
            action,
            { error: Throwable? -> MessageHelpers.showMessage(context, ErrorMessages.describe(error)) },
            {
                getVideo()?.let { getCallback()?.onItemAction(it, VideoMenuCallback.ACTION_REMOVE) }
                GeneralData.instance(context).setPlaylistOrder(video.playlistId, -1)
                MessageHelpers.showMessage(context, context?.getString(R.string.removed_from_playlists))
            }
        )
    }

    private fun savePlaylist(video: Video) {
        val manager = YouTubeMediaItemService.instance()
        val mediaItem = video.mediaItem
        val action =
            if (mediaItem != null && mediaItem.playlistId != null) {
                manager.savePlaylistObserve(mediaItem)
            } else {
                manager.savePlaylistObserve(video.playlistId)
            }
        RxHelper.execute(
            action,
            { error: Throwable? -> MessageHelpers.showMessage(context, ErrorMessages.describe(error)) },
            { MessageHelpers.showMessage(context, context?.getString(R.string.saved_to_playlists)) }
        )
    }

    private fun getFirstPlaylistId(mediaGroup: MediaGroup?): String? {
        val mediaItems = mediaGroup?.mediaItems

        return mediaItems?.get(0)?.playlistId
    }

    protected fun appendCreatePlaylistButton() {
        if (!isCreatePlaylistEnabled) {
            return
        }

        val original = getVideo() ?: Video()

        val presenter = BrowsePresenter.instance(context)

        if (original.hasVideo() || !(presenter.isPlaylistsSection() && presenter.inForeground())) {
            return
        }

        getDialogPresenter().appendSingleButton(
            createPlaylistButton(R.string.create_playlist) { showCreatePlaylistDialog(original) }
        )
    }

    /**
     * Only offered signed in: signed out, Create playlist already keeps the playlist on this device
     */
    protected fun appendCreateLocalPlaylistButton() {
        if (!isCreateLocalPlaylistEnabled) {
            return
        }

        val original = getVideo() ?: Video()

        val presenter = BrowsePresenter.instance(context)

        if (original.hasVideo() || !(presenter.isPlaylistsSection() && presenter.inForeground())) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.create_local_playlist)) {
                showCreateLocalPlaylistDialog()
            }
        )
    }

    private fun showCreateLocalPlaylistDialog() {
        val context = requireContext()
        closeDialog()
        SimpleEditDialog.show(
            context,
            context.getString(R.string.create_local_playlist),
            context.getString(R.string.create_playlist_note),
            null
        ) { newValue ->
            RxHelper.execute(
                YouTubeMediaItemService.instance().createLocalPlaylistObserve(newValue),
                { error: Throwable? -> MessageHelpers.showMessage(context, error?.localizedMessage) },
                { BrowsePresenter.instance(context).refresh() }
            )
            true
        }
    }

    protected fun appendAddToNewPlaylistButton() {
        if (!isAddToNewPlaylistEnabled) {
            return
        }

        val original = getVideo() ?: Video()

        if (!original.hasVideo()) {
            return
        }

        getDialogPresenter().appendSingleButton(
            createPlaylistButton(R.string.add_video_to_new_playlist) { showCreatePlaylistDialog(original) }
        )
    }

    /**
     * A button that creates a playlist on YouTube. Greyed out, saying why, when the account has no channel: YouTube refuses
     * to create the playlist then. Signed out, the playlist is kept on this device.
     */
    private fun createPlaylistButton(titleResId: Int, callback: OptionCallback): OptionItem {
        val account = if (getSignInService().isSigned()) getSignInService().getSelectedAccount() else null
        val hasChannel = account == null || account.hasChannel()

        val button = UiOptionItem.from(
            requireContext().getString(titleResId),
            if (hasChannel) null else requireContext().getString(R.string.create_playlist_requires_channel),
            callback
        )
        button.setEnabled(hasChannel)

        return button
    }

    private fun showCreatePlaylistDialog(video: Video) {
        val context = requireContext()
        closeDialog()
        val title = context.getString(R.string.create_playlist)
        SimpleEditDialog.show(
            context,
            title,
            // Signed out, the playlist is kept on this device only
            if (getSignInService().isSigned()) title else context.getString(R.string.create_playlist_note),
            null
        ) { newValue ->
            val manager = YouTubeMediaItemService.instance()
            var mediaItem: MediaItem? = null
            if (video.hasVideo()) {
                mediaItem = video.mediaItem ?: SimpleMediaItem.from(video)
            }
            val action = manager.createPlaylistObserve(newValue, mediaItem)
            RxHelper.execute(
                action,
                { error: Throwable? ->
                    if (error !is LocalPlaylistException) {
                        MessageHelpers.showMessage(context, ErrorMessages.describe(error))
                    } else {
                        // Signed in, YouTube refused it: the playlist was kept on this device only
                        MessageHelpers.showLongMessage(context, R.string.create_playlist_note)
                        if (!video.hasVideo()) { // Playlists section
                            BrowsePresenter.instance(context).refresh()
                        }
                    }
                },
                {
                    if (!video.hasVideo()) { // Playlists section
                        BrowsePresenter.instance(context).refresh()
                    } else {
                        MessageHelpers.showMessage(context, context.getString(R.string.saved_to_playlists))
                    }
                }
            )
            true
        }
    }

    protected fun appendCopyPlaylistToYouTubeButton() {
        if (!isCopyPlaylistToYouTubeEnabled) {
            return
        }

        val original = getVideo() ?: return

        val presenter = BrowsePresenter.instance(context)

        if (!(presenter.isPlaylistsSection() && presenter.inForeground()) ||
            !YouTubeMediaItemService.instance().isLocalPlaylist(original.playlistId)
        ) {
            return
        }

        getDialogPresenter().appendSingleButton(
            createPlaylistButton(R.string.copy_playlist_to_youtube) { copyPlaylistToYouTube(original) }
        )
    }

    private fun copyPlaylistToYouTube(video: Video) {
        closeDialog()
        RxHelper.execute(
            YouTubeMediaItemService.instance().copyPlaylistToYouTubeObserve(video.playlistId),
            { error: Throwable? -> MessageHelpers.showMessage(context, ErrorMessages.describe(error)) },
            {
                MessageHelpers.showMessage(context, R.string.copied_to_youtube)
                BrowsePresenter.instance(context).refresh()
            }
        )
    }

    /**
     * Of a playlist kept on this device: its videos are added to a playlist on YouTube that's picked, the ones that one hasn't yet.
     * Signed in only (see VideoMenuPresenter.initMenuMapping).
     */
    protected fun appendMergePlaylistButton() {
        if (!isMergePlaylistEnabled) {
            return
        }

        val original = getVideo() ?: return

        val presenter = BrowsePresenter.instance(context)

        if (!(presenter.isPlaylistsSection() && presenter.inForeground()) ||
            !YouTubeMediaItemService.instance().isLocalPlaylist(original.playlistId)
        ) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.merge_playlist)) { loadMergeTargets(original) }
        )
    }

    private fun loadMergeTargets(video: Video) {
        MessageHelpers.showMessage(context, R.string.wait_data_loading)
        RxHelper.execute(
            YouTubeMediaItemService.instance().getPlaylistsInfoObserve(null),
            { playlistInfos -> showMergePlaylistDialog(video, playlistInfos) },
            { error: Throwable? -> MessageHelpers.showMessage(context, ErrorMessages.describe(error)) }
        )
    }

    /**
     * The playlists on YouTube the videos can go to: the account's own and Watch later, in the order of Add to playlist. Not the ones
     * kept on this device, and not Liked videos: a video added to it is liked.
     */
    private fun showMergePlaylistDialog(video: Video, playlistInfosParam: List<PlaylistInfo>?) {
        var playlistInfos = playlistInfosParam
        val itemService = YouTubeMediaItemService.instance()
        val options = ArrayList<OptionItem>()

        if (playlistInfos != null) {
            if (MainUIData.instance(context).getAddToPlaylistSorting() == MainUIData.ADD_TO_PLAYLIST_SORTING_NAME) {
                playlistInfos = itemService.sortPlaylistsByTitle(playlistInfos)
            }

            for (playlistInfo in playlistInfos) {
                if (itemService.isKeptOnDevice(playlistInfo) || LIKED_PLAYLIST_ID == playlistInfo.playlistId) {
                    continue
                }

                options.add(
                    UiOptionItem.from(playlistInfo.title) { confirmMergePlaylist(video, playlistInfo) }
                )
            }
        }

        if (options.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.no_youtube_playlists)
            return
        }

        MessageHelpers.cancelToasts()
        val dialogPresenter = AppDialogPresenter.instance(context)
        val title = requireContext().getString(R.string.merge_playlist_into, video.title)
        dialogPresenter.appendStringsCategory(title, options)
        dialogPresenter.showDialog(title)
    }

    private fun confirmMergePlaylist(video: Video, target: PlaylistInfo) {
        val context = requireContext()
        AppDialogUtil.showConfirmationDialog(
            context,
            context.getString(R.string.merge_playlist_confirm, video.title, target.title)
        ) {
            closeDialog()
            mergePlaylist(video, target)
        }
    }

    private fun mergePlaylist(video: Video, target: PlaylistInfo) {
        val context = requireContext()
        // One request a video: a big playlist takes a while
        MessageHelpers.showLongMessage(context, context.getString(R.string.merging_playlist, target.title))
        RxHelper.execute(
            YouTubeMediaItemService.instance().mergePlaylistToYouTubeObserve(video.playlistId, target.playlistId),
            { result ->
                val mergeResult = checkNotNull(result)
                // Into Watch later: its videos count in the app right away, as when added one by one (see AppDialogUtil)
                for (videoId in mergeResult.getAddedVideoIds()) {
                    WatchLaterManager.onPlaylistEdited(context, target.playlistId, Video.from(videoId), true)
                }

                MessageHelpers.showLongMessage(context, getMergeMessage(video, target, mergeResult))

                if (mergeResult.getAddedCount() > 0) {
                    BrowsePresenter.instance(context).refresh()
                }
            },
            { error: Throwable? -> MessageHelpers.showLongMessage(context, ErrorMessages.describe(error)) }
        )
    }

    private fun getMergeMessage(video: Video, target: PlaylistInfo, result: PlaylistMergeResult): String {
        val added = result.getAddedCount()
        val existing = result.getExistingCount()
        val failed = result.getFailedCount()
        val context = requireContext()

        if (added == 0 && existing == 0 && failed == 0) {
            return context.getString(R.string.merge_playlist_empty, video.title)
        }

        if (added == 0 && failed == 0) {
            return context.getString(R.string.merge_playlist_all_there, target.title)
        }

        val message = StringBuilder(
            context.resources.getQuantityString(R.plurals.merge_playlist_added, added, added, target.title)
        )

        if (existing > 0) {
            message.append('\n').append(
                context.resources.getQuantityString(R.plurals.merge_playlist_existing, existing, existing)
            )
        }

        if (failed > 0) {
            message.append('\n').append(
                context.resources.getQuantityString(R.plurals.merge_playlist_failed, failed, failed)
            )
        }

        return message.toString()
    }

    protected fun appendRenamePlaylistButton() {
        if (!isRenamePlaylistEnabled) {
            return
        }

        val original = getVideo() ?: return

        val presenter = BrowsePresenter.instance(context)

        if (!(presenter.isPlaylistsSection() && presenter.inForeground()) || isBuiltInPlaylist(original)) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.rename_playlist)) {
                showRenamePlaylistDialog(original)
            }
        )
    }

    private fun showRenamePlaylistDialog(video: Video) {
        if (video.hasPlaylist()) {
            showRenamePlaylistDialogSimple(video)
        } else {
            showRenamePlaylistDialogUploads(video)
        }
    }

    private fun showRenamePlaylistDialogUploads(video: Video) {
        MessageHelpers.showMessage(context, R.string.wait_data_loading)
        serviceManager.loadChannelUploads(
            video,
            { mediaGroup ->
                val mediaItems = mediaGroup?.mediaItems ?: return@loadChannelUploads // crash fix

                val firstItem = mediaItems[0]
                video.playlistId = firstItem?.playlistId

                showRenamePlaylistDialogSimple(video)
            }
        )
    }

    private fun showRenamePlaylistDialogSimple(video: Video) {
        if (video.playlistId == null) {
            MessageHelpers.showMessage(context, R.string.cant_rename_empty_playlist)
            return
        }

        closeDialog()

        val context = requireContext()
        SimpleEditDialog.show(
            context,
            context.getString(R.string.rename_playlist),
            video.title
        ) { newValue ->
            val manager = YouTubeMediaItemService.instance()
            val action = manager.renamePlaylistObserve(video.playlistId, newValue)
            RxHelper.execute(
                action,
                { MessageHelpers.showMessage(context, R.string.owned_playlist_warning) },
                {
                    video.title = newValue
                    BrowsePresenter.instance(context).syncItem(video)
                }
            )
            true
        }
    }

    protected fun appendToggleHistoryButton() {
        if (!isToggleHistoryEnabled) {
            return
        }

        val original = getVideo()

        if (original != null && original.isChapter) {
            return
        }

        val section = getSection()
        if (section != null && section.id != MediaGroup.TYPE_HISTORY) {
            return
        }

        val generalData = GeneralData.instance(context)

        if (generalData.isHistoryPaused) {
            // Enabled where it was disabled: locally only, or on the account globally too
            appendHistoryStateButton(
                R.string.enable_history,
                if (generalData.getHistoryState() == GeneralData.HISTORY_PAUSED) {
                    GeneralData.HISTORY_ENABLED
                } else {
                    GeneralData.HISTORY_AUTO
                }
            )
        } else {
            appendHistoryStateButton(R.string.disable_history_local, GeneralData.HISTORY_DISABLED)
            appendHistoryStateButton(R.string.disable_history_global, GeneralData.HISTORY_PAUSED)
        }
    }

    private fun appendHistoryStateButton(titleResId: Int, historyState: Int) {
        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(titleResId)) {
                serviceManager.applyHistoryState(context, historyState)
                getDialogPresenter().closeDialog()
            }
        )
    }

    protected fun appendClearHistoryButton() {
        if (!isClearHistoryEnabled) {
            return
        }

        val presenter = BrowsePresenter.instance(context)

        if (!(presenter.isHistorySection() && presenter.inForeground())) {
            return
        }

        getDialogPresenter().appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.clear_history)) {
                AppDialogUtil.showConfirmationDialog(
                    requireContext(),
                    requireContext().getString(R.string.clear_history)
                ) {
                    serviceManager.clearHistory(context) {
                        getDialogPresenter().closeDialog()
                        presenter.refresh()
                    }
                }
            }
        )
    }

    protected open fun updateEnabledMenuItems() {
        val mainUIData = MainUIData.instance(context)
        val menu = getMenu()

        isPinToSidebarEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)
        isSaveRemovePlaylistEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
        isCreatePlaylistEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_CREATE_PLAYLIST)
        isCreateLocalPlaylistEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_CREATE_LOCAL_PLAYLIST)
        isRenamePlaylistEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_RENAME_PLAYLIST)
        isCopyPlaylistToYouTubeEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE)
        isMergePlaylistEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_MERGE_PLAYLIST)
        isAddToHomeRowsEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_ADD_TO_HOME_ROWS)
        // Another account would leave Child mode (it's kept per account)
        isAccountSelectionEnabled = !GeneralData.instance(context).isChildModeEnabled &&
            mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SELECT_ACCOUNT)
        isAddToNewPlaylistEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_ADD_TO_NEW_PLAYLIST)
        isToggleHistoryEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_TOGGLE_HISTORY)
        isClearHistoryEnabled = mainUIData.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_CLEAR_HISTORY)
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        private const val LIKED_PLAYLIST_ID = "LL" // Liked videos (see BrowseApiHelper.LIKED_PLAYLIST)

        private fun createPinnedPlaylist(video: Video?): Video? {
            if (video == null) {
                return null
            }

            val section = Video.from(video)
            section.videoId = null
            section.channelId = null
            section.reloadPageKey = null // reset to proper comparison
            section.title = video.createPlaylistTitle()

            return section
        }

        private fun createPinnedChannel(video: Video?): Video? {
            if (video == null) {
                return null
            }

            val section = Video.from(video)
            section.videoId = null
            section.playlistId = null
            section.playlistParams = null // reset to proper comparison
            section.title = video.createChannelTitle()

            return section
        }

        /**
         * Named after the channel only: Video.createChannelTitle adds the playlist of a video of one. Without the reload key of the
         * video's row and the video's media item (see Video.sync): the section would load that row, not the channel (see
         * ContentService.getGroup, ChannelUploadsPresenter.obtainUploadsObservable).
         * @return null when the metadata doesn't name the channel (e.g. a private video of a playlist)
         */
        private fun createPinnedChannelOfVideo(video: Video): Video? {
            if (!video.hasChannel()) {
                return null
            }

            val section = createPinnedChannel(video) ?: return null
            val author = video.getAuthor()

            if (author != null) {
                section.title = author
            }

            section.reloadPageKey = null
            section.mediaItem = null

            return section
        }

        /**
         * Watch later and Liked videos: YouTube's own, they can't be deleted or renamed (see PlaylistService.removePlaylist and
         * PlaylistServiceWrapper.renameCachedPlaylist)
         */
        private fun isBuiltInPlaylist(video: Video): Boolean =
            Helpers.equalsAny(video.findPlaylistId(), WatchLaterManager.WATCH_LATER_PLAYLIST_ID, LIKED_PLAYLIST_ID)
    }
}
