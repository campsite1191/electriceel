package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu

import android.content.Context
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.MenuAction
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SplashView
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog

class SectionMenuPresenter private constructor(context: Context) : BaseMenuPresenter(context) {
    private val dialogPresenter: AppDialogPresenter = AppDialogPresenter.instance(context)
    private var video: Video? = null
    private var section: BrowseSection? = null
    private var isReturnToBackgroundVideoEnabled = false
    private var isMarkAllChannelsWatchedEnabled = false
    private var isRefreshEnabled = false
    private var isMoveSectionUpEnabled = false
    private var isMoveSectionDownEnabled = false
    private var isRenameSectionEnabled = false
    private val menuMapping = HashMap<Long, MenuAction>()

    init {
        initMenuMapping()
    }

    override fun getVideo(): Video? = video

    override fun getMenu(): Int = MainUIData.MENU_SIDEBAR

    override fun getSection(): BrowseSection? = section

    override fun getDialogPresenter(): AppDialogPresenter = dialogPresenter

    override fun getCallback(): VideoMenuCallback? = null

    fun showMenu(section: BrowseSection?) {
        if (section == null) {
            return
        }

        disposeActions()

        this.section = section
        val data = section.getData()
        video = if (data is Video) data else null

        MediaServiceManager.instance().authCheck(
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

        for (menuItem in MainUIData.instance(context).getMenuItemsOrdered(MainUIData.MENU_SIDEBAR)) {
            menuMapping[menuItem]?.run()
        }

        if (!dialogPresenter.isEmpty()) {
            val title = section?.getTitle()
            dialogPresenter.showDialog(title) { disposeActions() }
        }
    }

    private fun prepareAndShowDialogUnsigned() {
        val context = context ?: return

        appendReturnToBackgroundVideoButton()
        appendRefreshButton()

        for (menuItem in MainUIData.instance(context).getMenuItemsOrdered(MainUIData.MENU_SIDEBAR)) {
            val menuAction = menuMapping[menuItem]
            if (menuAction != null && !menuAction.isAuth()) {
                menuAction.run()
            }
        }

        if (!dialogPresenter.isEmpty()) {
            val title = section?.getTitle()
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
                val browseView = BrowsePresenter.instance(context).view
                if (browseView != null) {
                    browseView.focusOnContent()
                    BrowsePresenter.instance(context).refresh()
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
                //dialogPresenter.closeDialog();
                BrowsePresenter.instance(context).moveSectionUp(section)
            }
        )
    }

    private fun appendMoveSectionDownButton() {
        if (!isMoveSectionDownEnabled || !canMoveSection()) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.move_section_down)) {
                //dialogPresenter.closeDialog();
                BrowsePresenter.instance(context).moveSectionDown(section)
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
        val video = getVideo() ?: return

        if (section.isDefault() || (!video.hasPlaylist() && !video.hasReloadPageKey() && !video.hasChannel())) {
            return
        }

        dialogPresenter.appendSingleButton(
            UiOptionItem.from(requireContext().getString(R.string.rename_section)) {
                dialogPresenter.closeDialog()
                SimpleEditDialog.show(
                    context,
                    requireContext().getString(R.string.rename_section),
                    section.getTitle()
                ) { newValue ->
                    section.setTitle(newValue)
                    BrowsePresenter.instance(context).renameSection(section)
                    true
                }
            }
        )
    }

    private fun appendReturnToBackgroundVideoButton() {
        if (!isReturnToBackgroundVideoEnabled || !PlaybackPresenter.instance(context).isRunningInBackground()) {
            return
        }

        dialogPresenter.appendSingleButton(
            // Assume that the Playback view already blocked and remembered.
            UiOptionItem.from(requireContext().getString(R.string.return_to_background_video)) {
                getViewManager().startView(SplashView::class.java)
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

                val serviceManager = MediaServiceManager.instance()

                MessageHelpers.showMessage(context, R.string.wait_data_loading)

                serviceManager.loadSubscribedChannels { group ->
                    processNextChannel(serviceManager, checkNotNull(group!!.mediaItems).iterator())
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

                    MediaServiceManager.instance().removeWatchedFromWatchLater(
                        requireContext(),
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
        val presenter = BrowsePresenter.instance(requireContext())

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
        //RxUtils.disposeActions(mPlaylistAction);
    }

    override fun updateEnabledMenuItems() {
        super.updateEnabledMenuItems()

        isReturnToBackgroundVideoEnabled = true
        isRefreshEnabled = true
        isMarkAllChannelsWatchedEnabled = true

        val mainUIData = MainUIData.instance(requireContext())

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
            { appendUnpinVideoFromSidebarButton(); appendUnpinSectionFromSidebarButton() }, false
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

        for (provider in ContextMenuManager(requireContext()).getProviders()) {
            if (provider.getMenuType() != ContextMenuProvider.MENU_TYPE_SECTION) {
                continue
            }
            menuMapping[provider.id] = MenuAction({ appendContextMenuItem(provider) }, false)
        }
    }

    private fun appendContextMenuItem(provider: ContextMenuProvider) {
        val mainUIData = MainUIData.instance(requireContext())
        val video = getVideo()
        if (mainUIData.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, provider.id) && provider.isEnabled(video)) {
            dialogPresenter.appendSingleButton(
                UiOptionItem.from(requireContext().getString(provider.getTitleResId())) {
                    provider.onClicked(checkNotNull(video), getCallback())
                }
            )
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        private const val TAG = "SectionMenuPresenter"

        @JvmStatic
        fun instance(context: Context): SectionMenuPresenter = SectionMenuPresenter(context)
    }
}
