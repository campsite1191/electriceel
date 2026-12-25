package com.campsite1191.cove.presenter.dialogs.menu

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.MenuAction
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.BrowseView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SectionMenuPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val dialogPresenter: AppDialogPresenter,
    private val mediaServiceManager: MediaServiceManager
) : BaseMenuPresenter(context) {
    private var video: Video? = null
    private var section: BrowseSection? = null
    private var isReturnToBackgroundVideoEnabled = false
    private var isMarkAllChannelsWatchedEnabled = false
    private var isRefreshEnabled = false
    private var isMoveSectionUpEnabled = false
    private var isMoveSectionDownEnabled = false
    private var isRenameSectionEnabled = false
    private val menuMapping = HashMap<Long, MenuAction>()

    // Added when the menu is shown, with the caller's context: the providers make dialogs, which need an activity's
    private var areContextMenuProvidersAdded = false

    init {
        initMenuMapping()
    }

    override val videoProp: Video? get() = video

    override val menuValue: Int get() = MainUIData.MENU_SIDEBAR

    override val sectionValue: BrowseSection? get() = section

    override val dialogPresenterValue: AppDialogPresenter get() = dialogPresenter

    override val callbackValue: VideoMenuCallback? get() = null

    fun showMenu(section: BrowseSection?) {
        if (section == null) {
            return
        }

        disposeActions()

        this.section = section
        val data = section.data
        video = if (data is Video) data else null
        addContextMenuProviders()

        mediaServiceManager.authCheck(
            { obtainPlaylistsAndShowDialogSigned() },
            { prepareAndShowDialogUnsigned() }
        )
    }

    private fun obtainPlaylistsAndShowDialogSigned() {
        prepareAndShowDialogSigned()
    }

    private fun prepareAndShowDialogSigned() {
        val context = context ?: return

        // Not in the settings: first, then the ones in their order
        appendReturnToBackgroundVideoButton()
        appendRefreshButton()
        appendMarkAllChannelsWatchedButton()
        appendRemoveWatchedButton()

        for (menuItem in MainUIDataEntryPoint.from(context).getMenuItemsOrdered(MainUIData.MENU_SIDEBAR)) {
            menuMapping[menuItem]?.run()
        }

        if (!dialogPresenter.isEmpty()) {
            val title = section?.title
            dialogPresenter.showDialog(title) { disposeActions() }
        }
    }

    private fun prepareAndShowDialogUnsigned() {
        val context = context ?: return

        appendReturnToBackgroundVideoButton()
        appendRefreshButton()

        for (menuItem in MainUIDataEntryPoint.from(context).getMenuItemsOrdered(MainUIData.MENU_SIDEBAR)) {
            val menuAction = menuMapping[menuItem]
            if (menuAction != null && !menuAction.isAuth()) {
                menuAction.run()
            }
        }

        if (!dialogPresenter.isEmpty()) {
            val title = section?.title
            dialogPresenter.showDialog(title) { disposeActions() }
        }
    }

    private fun appendRefreshButton() {
        val context = context ?: return

        if (!isRefreshEnabled) {
            return
        }

        val section = section
        if (section == null || section.id == MediaGroup.TYPE_SETTINGS) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(context.getString(R.string.refresh_section)) {
                val browseView = BrowseEntryPoint.from(context).view
                if (browseView != null) {
                    browseView.focusOnContent()
                    BrowseEntryPoint.from(context).refresh()
                }
                dialogPresenter.closeDialog()
            }
        )
    }

    private fun appendMoveSectionUpButton() {
        if (!isMoveSectionUpEnabled || !canMoveSection()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.move_section_up)) {
                // dialogPresenter.closeDialog();
                BrowseEntryPoint.from(context).moveSectionUp(section)
            }
        )
    }

    private fun appendMoveSectionDownButton() {
        if (!isMoveSectionDownEnabled || !canMoveSection()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.move_section_down)) {
                // dialogPresenter.closeDialog();
                BrowseEntryPoint.from(context).moveSectionDown(section)
            }
        )
    }

    /**
     * Settings is always last (see SidebarService.keepSettingsLast)
     */
    private fun canMoveSection(): Boolean {
        val section = section
        return section != null && section.id != MediaGroup.TYPE_SETTINGS
    }

    private fun appendRenameSectionButton() {
        if (!isRenameSectionEnabled) {
            return
        }

        val section = section ?: return
        val video = videoProp ?: return

        if (section.isDefault() || (!video.hasPlaylist() && !video.hasReloadPageKey() && !video.hasChannel())) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.rename_section)) {
                dialogPresenter.closeDialog()
                SimpleEditDialog.show(
                    context,
                    requireContext().getString(R.string.rename_section),
                    section.title
                ) { newValue ->
                    section.title = newValue
                    BrowseEntryPoint.from(context).renameSection(section)
                    true
                }
            }
        )
    }

    private fun appendReturnToBackgroundVideoButton() {
        if (!isReturnToBackgroundVideoEnabled || !PlaybackEntryPoint.from(requireNotNull(context)).isRunningInBackground()) {
            return
        }

        dialogPresenter.appendSingleButton(
            // Assume that the Playback view already blocked and remembered.
            UiOptionItem.from(requireContext().getString(R.string.return_to_background_video)) {
                viewManager.startView(BrowseView::class.java)
            }
        )
    }

    private fun appendMarkAllChannelsWatchedButton() {
        if (!isMarkAllChannelsWatchedEnabled) {
            return
        }

        val section = section
        if (section == null || section.id != MediaGroup.TYPE_CHANNEL_UPLOADS) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.mark_all_channels_watched)) {
                dialogPresenter.closeDialog()

                MessageHelpers.showMessage(context, R.string.wait_data_loading)

                mediaServiceManager.loadSubscribedChannels { group ->
                    processNextChannel(mediaServiceManager, checkNotNull(requireNotNull(group).mediaItems).iterator())
                }
            }
        )
    }

    /**
     * Only in the Watch later section. YouTube picks the videos: every one with any of it watched.
     */
    private fun appendRemoveWatchedButton() {
        val section = section
        if (section == null || section.id != MediaGroup.TYPE_WATCH_LATER) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.remove_watched_videos)) {
                AppDialogUtil.showConfirmationDialog(
                    requireContext(),
                    requireContext().getString(R.string.remove_watched_videos)
                ) {
                    dialogPresenter.closeDialog()
                    MessageHelpers.showMessage(context, R.string.wait_data_loading)

                    mediaServiceManager.removeWatchedFromWatchLater(
                        {
                            refreshWatchLaterSection()
                            MessageHelpers.showMessage(context, R.string.msg_done)
                        },
                        { error ->
                            // YouTube might have removed them all the same (see removeWatchedFromWatchLater)
                            refreshWatchLaterSection()
                            MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                        }
                    )
                }
            }
        )
    }

    private fun refreshWatchLaterSection() {
        val presenter = BrowseEntryPoint.from(requireContext())

        if (presenter.isWatchLaterSection()) {
            presenter.refresh()
        }
    }

    private fun processNextChannel(serviceManager: MediaServiceManager, iterator: Iterator<MediaItem?>) {
        if (iterator.hasNext()) {
            val next = iterator.next() ?: return

            if (!next.hasNewContent()) {
                processNextChannel(serviceManager, iterator)
                return
            }

            MessageHelpers.showMessage(context, next.title)
            serviceManager.loadChannelUploads(next) { _ -> processNextChannel(serviceManager, iterator) }
        } else {
            MessageHelpers.showMessage(context, R.string.msg_done)
        }
    }

    private fun disposeActions() {
        // RxUtils.disposeActions(mPlaylistAction);
    }

    override fun updateEnabledMenuItems() {
        super.updateEnabledMenuItems()

        isReturnToBackgroundVideoEnabled = true
        isRefreshEnabled = true
        isMarkAllChannelsWatchedEnabled = true

        val mainUIData = MainUIDataEntryPoint.from(requireContext())

        isMoveSectionUpEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_MOVE_SECTION_UP)
        isMoveSectionDownEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_MOVE_SECTION_DOWN)
        isRenameSectionEnabled = mainUIData.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_RENAME_SECTION)
    }

    /**
     * The items of the menu in the settings (see MainUIData.MENU_SIDEBAR). Those for the signed in only are like before they
     * followed an order.
     */
    private fun initMenuMapping() {
        menuMapping.clear()

        // Only one of them at a time: the pinned channel or playlist, or the section
        menuMapping[MainUIData.MENU_ITEM_PIN_TO_SIDEBAR] = MenuAction(
            {
                appendUnpinVideoFromSidebarButton()
                appendUnpinSectionFromSidebarButton()
            },
            false
        )
        menuMapping[MainUIData.MENU_ITEM_ADD_TO_HOME_ROWS] = MenuAction({ appendToggleSectionHomeRowButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_SELECT_ACCOUNT] = MenuAction({ appendAccountSelectionButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_MOVE_SECTION_UP] = MenuAction({ appendMoveSectionUpButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_MOVE_SECTION_DOWN] = MenuAction({ appendMoveSectionDownButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_RENAME_SECTION] = MenuAction({ appendRenameSectionButton() }, false)
        menuMapping[MainUIData.MENU_ITEM_CREATE_PLAYLIST] = MenuAction({ appendCreatePlaylistButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_CREATE_LOCAL_PLAYLIST] = MenuAction({ appendCreateLocalPlaylistButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_TOGGLE_HISTORY] = MenuAction({ appendToggleHistoryButton() }, true)
        menuMapping[MainUIData.MENU_ITEM_CLEAR_HISTORY] = MenuAction({ appendClearHistoryButton() }, false)
    }

    private fun addContextMenuProviders() {
        if (areContextMenuProvidersAdded) {
            return
        }
        areContextMenuProvidersAdded = true

        for (provider in ContextMenuManager(requireContext()).providersValue) {
            if (provider.menuType != ContextMenuProvider.MENU_TYPE_SECTION) {
                continue
            }
            menuMapping[provider.id] = MenuAction({ appendContextMenuItem(provider) }, false)
        }
    }

    private fun appendContextMenuItem(provider: ContextMenuProvider) {
        val mainUIData = MainUIDataEntryPoint.from(requireContext())
        val video = videoProp
        if (mainUIData.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, provider.id) && provider.isEnabled(video)) {
            dialogPresenter.appendSingleButton(
                UiOptionItem.from(requireContext().getString(provider.titleResId)) {
                    provider.onClicked(checkNotNull(video), callbackValue)
                }
            )
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        private const val TAG = "SectionMenuPresenter"
    }
}
