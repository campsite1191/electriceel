package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import android.os.Build
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.DeArrowData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.HomeRowsData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.MainUIData.ColorScheme
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.manager.CoveBaseActivity
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import com.campsite1191.cove.presenter.service.SidebarService
import com.campsite1191.cove.util.ClickbaitRemover
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MainUISettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    override val mainUIData: MainUIData,
    private val homeRowsData: HomeRowsData,
    override val generalData: GeneralData,
    private val deArrowData: DeArrowData,
    override val sidebarService: SidebarService,
    private val channelGroupService: ChannelGroupServiceWrapper
) : BasePresenter<Void>(context) {
    private var restartApp = false
    private val onFinish = {
        if (restartApp) {
            restartApp = false
            MessageHelpers.showLongMessage(context, R.string.msg_restart_app)
        }
    }

    /**
     * The Button options card of the User interface settings, in General: the buttons at the top of the main window (were in General)
     */
    fun showButtons() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_buttons_options),
            panel { appendButtonsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showButtons shows (see SettingsPanel)
     */
    fun appendButtonsRows(rows: SettingsRows) {
        appendTopButtonsCategory(rows)
    }

    /**
     * The Theme card of the User interface settings (was Color scheme options, in General)
     */
    fun showColors() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.color_scheme),
            panel { appendColorsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showColors shows (see SettingsPanel)
     */
    fun appendColorsRows(rows: SettingsRows) {
        appendColorScheme(rows)
    }

    /**
     * The Scale options card of the User interface settings, in General: the UI scale and the video grid scale (were in General)
     */
    fun showScale() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_scale_options),
            panel { appendScaleRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showScale shows (see SettingsPanel)
     */
    fun appendScaleRows(settingsPresenter: SettingsRows) {
        appendScaleUI(settingsPresenter)
        appendVideoGridScale(settingsPresenter)
    }

    /**
     * The Card options card of the User interface settings, in General: the cards and where their thumbnails come from (were in General)
     */
    fun showCards() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_cards_options),
            panel { appendCardsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showCards shows (see SettingsPanel)
     */
    fun appendCardsRows(settingsPresenter: SettingsRows) {
        appendCardTextScrollSpeed(settingsPresenter)
        appendCardPreviews(settingsPresenter)
        appendCardStyle(settingsPresenter)
        appendThumbSource(settingsPresenter)
    }

    /**
     * The Time options card of the User interface settings, in General: the time format and the clock of Home (were in Misc). The
     * clocks of the player are in its own Time options (see PlayerSettingsPresenter.showTime).
     */
    fun showTime() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_time_options),
            panel { appendTimeRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showTime shows (see SettingsPanel)
     */
    fun appendTimeRows(rows: SettingsRows) {
        appendTimeCategory(rows)
    }

    private fun appendTimeCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.app_corner_clock),
                { option ->
                    generalData.isGlobalClockEnabled = option.isSelected()
                    restartApp = true
                },
                generalData.isGlobalClockEnabled
            )
        )

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.settings_time_options), options)
    }

    /**
     * The Channel options card of the User interface settings, in General: the options of the Channels section (were in General and
     * Misc). Its sorting is in Sort options (see showSorting).
     */
    fun showChannels() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_channels_options),
            panel { appendChannelsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showChannels shows (see SettingsPanel)
     */
    fun appendChannelsRows(rows: SettingsRows) {
        appendChannelOptionsCategory(rows)
    }

    /**
     * The Sort options card of the User interface settings, in General: the sorting of the Channels section (was in Channel options),
     * of the Playlists section and of the playlists of Add/Remove from playlist
     */
    fun showSorting() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_sort_options),
            panel { appendSortingRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showSorting shows (see SettingsPanel)
     */
    fun appendSortingRows(rows: SettingsRows) {
        appendChannelSortingCategory(rows)
        appendPlaylistsSortingCategory(rows)
        appendAddToPlaylistSortingCategory(rows)
    }

    private fun appendChannelOptionsCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.channels_old_look),
                { optionItem ->
                    mainUIData.isUploadsOldLookEnabled = optionItem.isSelected()
                    restartApp = true
                },
                mainUIData.isUploadsOldLookEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.channels_filter),
                { optionItem -> mainUIData.isChannelsFilterEnabled = optionItem.isSelected() },
                mainUIData.isChannelsFilterEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.channel_search_bar),
                { optionItem -> mainUIData.isChannelSearchBarEnabled = optionItem.isSelected() },
                mainUIData.isChannelSearchBarEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.channels_auto_load),
                { optionItem -> mainUIData.isUploadsAutoLoadEnabled = optionItem.isSelected() },
                mainUIData.isUploadsAutoLoadEnabled
            )
        )

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.settings_channels_options), options)
    }

    /**
     * The Misc options card of the User interface settings, in General (was Misc in the General panel)
     */
    fun showMisc() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_misc_options),
            panel { appendMiscRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showMisc shows (see SettingsPanel)
     */
    fun appendMiscRows(rows: SettingsRows) {
        appendMiscCategory(rows)
    }

    /**
     * The Sidebar card of the User interface settings (was the Boot to section and Set-up sections cards of General): its
     * sections, their order and the one booted to
     */
    fun showSidebar() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.sidebar),
            panel { appendSidebarRows(it) },
            null
        )
    }

    /**
     * The rows of the panel showSidebar shows (see SettingsPanel)
     */
    fun appendSidebarRows(dialog: SettingsRows) {
        val sections: OptionItem = UiOptionItem.from(requireNotNull(context).getString(R.string.side_panel_sections)) { showEnabledSections() }
        // Opens a list: its rows are found by the settings search (see setPanel)
        sections.updateMenu(true)
        sections.updatePanel(panel { appendEnabledSections(it) })
        dialog.appendSingleButton(sections)
        val sidebarOrder: OptionItem = UiOptionItem.from(requireNotNull(context).getString(R.string.sidebar_order)) { showSidebarOrder() }
        // Opens a list: its items are found by the settings search (see setPanel)
        sidebarOrder.updateMenu(true)
        sidebarOrder.updatePanel(panel { appendSidebarOrderRows(it) })
        dialog.appendSingleButton(sidebarOrder)
        val bootTo: OptionItem = UiOptionItem.from(requireNotNull(context).getString(R.string.boot_to_section)) { showBootToSection() }
        bootTo.updateMenu(true)
        bootTo.updatePanel(panel { appendBootToSection(it) })
        dialog.appendSingleButton(bootTo)
    }

    private fun showBootToSection() {
        showCategory(R.string.boot_to_section, panel { appendBootToSection(it) })
    }

    private fun showEnabledSections() {
        showCategory(R.string.side_panel_sections, panel { appendEnabledSections(it) })
    }

    /**
     * The sections and pinned items of the sidebar put in order with the remote (see OptionCategory.reorderList). Read again
     * each time it's opened. Not Settings: it's always last (see SidebarService.keepSettingsLast).
     */
    private fun showSidebarOrder() {
        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        appendSidebarOrderRows(dialog)
        dialog.showDialog()
    }

    private fun appendSidebarOrderRows(dialog: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        // The ones without a title come after them (see SidebarService.setPinnedItemsOrder)
        for (item in sidebarService.pinnedItemsValue) {
            val title = getSectionTitle(item)

            if (title != null && requireNotNull(item).sectionId != MediaGroup.TYPE_SETTINGS) {
                options.add(UiOptionItem.from(title, null, false, item))
            }
        }

        dialog.appendReorderCategory(requireNotNull(context).getString(R.string.sidebar_order), options) { items ->
            val pinnedItems = mutableListOf<Video>()

            for (item in requireNotNull(items)) {
                pinnedItems.add(item.dataProp as Video)
            }

            BrowseEntryPoint.from(context).updateSectionsOrder(pinnedItems)
        }
    }

    /**
     * As in the sidebar: a section's name (see SidebarService.getDefaultSections), a pinned item's title
     */
    private fun getSectionTitle(item: Video?): String? {
        if (item == null) {
            return null
        }

        if (item.sectionId == -1) {
            return item.displayTitle()
        }

        for (section in sidebarService.defaultSectionsValue.entries) {
            if (section.value == item.sectionId) {
                return requireNotNull(context).getString(section.key)
            }
        }

        return null
    }

    /**
     * The Home card of the User interface settings: the rows of Home and their order (see HomeRowsData).
     * Home is loaded again once it's closed.
     */
    fun showHome() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.header_home),
            panel { appendHomeRows(it) },
            { BrowseEntryPoint.from(context).updateHomeRows() }
        )
    }

    /**
     * The rows of the panel showHome shows (see SettingsPanel)
     */
    fun appendHomeRows(settingsPresenter: SettingsRows) {
        val data: HomeRowsData = homeRowsData

        val homeRows: OptionItem = UiOptionItem.from(requireNotNull(context).getString(R.string.home_rows)) { showHomeRows() }
        // Opens a list: its rows are found by the settings search (see setPanel)
        homeRows.updateMenu(true)
        // Without the subscribed channels: they're loaded as it opens
        homeRows.updatePanel(panel { rows -> appendHomeRowsMenuRows(rows, null) })
        settingsPresenter.appendSingleButton(homeRows)

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.home_rows_order_youtube),
                requireNotNull(context).getString(R.string.home_rows_order_youtube_desc),
                { option ->
                    if (option.isSelected()) {
                        data.orderYouTubeRows()
                    } else {
                        data.resetYouTubeOrder()
                    }
                },
                data.isYouTubeOrdered()
            )
        )

        val homeRowsOrder: OptionItem = UiOptionItem.from(requireNotNull(context).getString(R.string.home_rows_order)) { showHomeRowsOrder() }
        // Opens a list: its items are found by the settings search (see setPanel)
        homeRowsOrder.updateMenu(true)
        homeRowsOrder.updatePanel(panel { appendHomeRowsOrderRows(it) })
        settingsPresenter.appendSingleButton(homeRowsOrder)
    }

    private fun showHomeRows() {
        MessageHelpers.showMessage(context, R.string.wait_data_loading)

        Coroutines.execute(
            contentService.subscribedChannelsWithIdsObserve,
            { channels: MediaGroup? -> showHomeRows(channels) },
            { showHomeRows(null) } // the added ones still can be removed
        )
    }

    /**
     * Rows: YouTube's rows that are on every load and the rest of them, but the ones Hide content takes out of Home anyway, then
     * Subscriptions. Subscription groups, as in "Add/Remove from subscription group". Channels: the subscribed ones by name, then the ones added
     * that aren't subscribed (e.g. from a video of Recommended).<br/>
     * Each under its label, set apart by a line. One with nothing in it is left out.
     */
    private fun showHomeRows(subscribedChannels: MediaGroup?) {
        MessageHelpers.cancelToasts()

        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        appendHomeRowsMenuRows(dialog, subscribedChannels)
        dialog.showDialog()
    }

    private fun appendHomeRowsMenuRows(dialog: SettingsRows, subscribedChannels: MediaGroup?) {
        val data: HomeRowsData = homeRowsData
        val rowOptions = mutableListOf<OptionItem>()
        val groupOptions = mutableListOf<OptionItem>()
        val channelOptions = mutableListOf<OptionItem>()
        val listedIds = HashSet<String>()
        val listedGroupIds = HashSet<String>()
        val channels: List<MediaItem?>? = subscribedChannels?.mediaItems
        val kinds: MutableList<Int> = ArrayList(HomeRowsData.youTubeKinds)
        kinds.add(MediaGroup.ROW_KIND_NONE) // the rest of them

        for (kind in kinds) {
            if (!isHiddenByHideContent(kind)) {
                rowOptions.add(
                    UiOptionItem.from(
                        requireNotNull(context).getString(getHomeRowKindTitle(kind)),
                        { option -> data.setYouTubeRowShown(kind, option.isSelected()) },
                        data.isYouTubeRowShown(kind)
                    )
                )
            }
        }

        rowOptions.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.header_subscriptions),
                { option -> data.applySubscriptionsAdded(option.isSelected()) },
                data.isSubscriptionsAdded()
            )
        )

        for (group in channelGroupService.channelGroups) {
            if (group != null && group.id != null && listedGroupIds.add(requireNotNull(group.id))) {
                groupOptions.add(createHomeRowChannelGroupOption(data, group.id, group.title))
            }
        }

        if (channels != null) {
            for (channel in channels) {
                val channelId = channel?.channelId

                if (channelId != null && listedIds.add(channelId)) {
                    channelOptions.add(
                        createHomeRowChannelOption(data, channelId, channel?.title ?: channelId)
                    )
                }
            }
        }

        // The added ones not listed above, they still can be removed: a group that's gone, a channel that isn't subscribed
        for (row in data.rows) {
            if (row.type == Row.TYPE_CHANNEL_GROUP && row.channelGroupId != null && listedGroupIds.add(row.channelGroupId)) {
                groupOptions.add(createHomeRowChannelGroupOption(data, requireNotNull(row.channelGroupId), getHomeRowTitle(row, data)))
            } else if (row.type == Row.TYPE_CHANNEL && row.channelId != null && listedIds.add(row.channelId)) {
                channelOptions.add(createHomeRowChannelOption(data, requireNotNull(row.channelId), getHomeRowTitle(row, data)))
            }
        }

        val options = mutableListOf<OptionItem>()
        appendHomeRowsSection(options, R.string.home_rows_section_rows, rowOptions)
        appendHomeRowsSection(options, R.string.subscription_groups, groupOptions)
        appendHomeRowsSection(options, R.string.header_channels, channelOptions)

        // Picked from what can be in Home: checkboxes
        dialog.appendCheckedCategory(requireNotNull(context).getString(R.string.home_rows), options)
    }

    /**
     * Under its label, after a line when there's a section above it (also the subscription groups of Set-up sections)
     */
    private fun appendHomeRowsSection(options: MutableList<OptionItem>, labelResId: Int, sectionOptions: List<OptionItem>) {
        if (sectionOptions.isEmpty()) {
            return
        }

        if (options.isNotEmpty()) {
            val separator: OptionItem = UiOptionItem.from("")
            separator.updateSeparator(true)
            options.add(separator)
        }

        val label: OptionItem = UiOptionItem.from(requireNotNull(context).getString(labelResId))
        label.updateLabel(true)
        options.add(label)
        options.addAll(sectionOptions)
    }

    /**
     * Hide content takes the rows of the kind out of Home: their videos, or the whole row
     */
    private fun isHiddenByHideContent(kind: Int): Boolean = when (kind) {
        MediaGroup.ROW_KIND_SHORTS -> MediaServiceData.instance.isContentHidden(MediaServiceData.CONTENT_SHORTS_HOME)
        MediaGroup.ROW_KIND_SHOWS -> ShowsDataEntryPoint.from(context).isHidingEnabled(MediaGroup.TYPE_HOME)
        MediaGroup.ROW_KIND_TOP_CHANNELS -> TopChannelsDataEntryPoint.from(context).isHidingEnabled(MediaGroup.TYPE_HOME)
        MediaGroup.ROW_KIND_SEARCH_TOPICS -> ExploreTopicsDataEntryPoint.from(context).isHidingEnabled(MediaGroup.TYPE_HOME)
        MediaGroup.ROW_KIND_WATCH_LATER -> WatchLaterDataEntryPoint.from(requireNotNull(context)).isHidingEnabled(MediaGroup.TYPE_HOME)
        else -> false
    }

    /**
     * In Home: an added row, or YouTube's not taken out by Home rows or Hide content. YouTube's rows as one (in YouTube's order)
     * are there while one of them is.
     */
    private fun isHomeRowShown(row: Row, data: HomeRowsData): Boolean {
        if (row.type == Row.TYPE_KIND) {
            return data.isShown(row) && !isHiddenByHideContent(row.kind)
        }

        if (row.type != Row.TYPE_YOUTUBE) {
            return true
        }

        if (data.isShown(row)) {
            return true
        }

        if (data.isYouTubeOrdered()) {
            return false
        }

        for (kind in HomeRowsData.youTubeKinds) {
            if (data.isYouTubeRowShown(kind) && !isHiddenByHideContent(kind)) {
                return true
            }
        }

        return false
    }

    /**
     * Checked, it's added at the top
     */
    private fun createHomeRowChannelOption(data: HomeRowsData, channelId: String, title: String?): OptionItem = UiOptionItem.from(
        title,
        { option ->
            if (option.isSelected()) {
                data.addChannel(channelId, title)
            } else {
                data.removeChannel(channelId)
            }
        },
        data.isChannelAdded(channelId)
    )

    /**
     * Checked, it's added at the top
     */
    private fun createHomeRowChannelGroupOption(data: HomeRowsData, channelGroupId: String, title: String?): OptionItem = UiOptionItem.from(
        title,
        { option ->
            if (option.isSelected()) {
                data.addChannelGroup(channelGroupId, title)
            } else {
                data.removeChannelGroup(channelGroupId)
            }
        },
        data.isChannelGroupAdded(channelGroupId)
    )

    /**
     * The rows put in order with the remote (see OptionCategory.reorderList). Read again each time it's opened.
     */
    private fun showHomeRowsOrder() {
        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        appendHomeRowsOrderRows(dialog)
        dialog.showDialog()
    }

    private fun appendHomeRowsOrderRows(dialog: SettingsRows) {
        val data: HomeRowsData = homeRowsData
        val options = mutableListOf<OptionItem>()

        // The rest come after them (see HomeRowsData.setRows)
        for (row in data.rows) {
            if (isHomeRowShown(row, data)) {
                options.add(UiOptionItem.from(getHomeRowTitle(row, data), null, false, row))
            }
        }

        dialog.appendReorderCategory(requireNotNull(context).getString(R.string.home_rows_order), options) { items ->
            val rows = mutableListOf<Row>()

            for (item in requireNotNull(items)) {
                rows.add(item.dataProp as Row)
            }

            data.applyRows(rows)
        }
    }

    private fun getHomeRowTitle(row: Row, data: HomeRowsData): String? = when (row.type) {
        Row.TYPE_YOUTUBE -> requireNotNull(context).getString(if (data.isYouTubeOrdered()) R.string.home_rows_other else R.string.home_rows_youtube)

        Row.TYPE_SUBSCRIPTIONS -> requireNotNull(context).getString(R.string.header_subscriptions)

        Row.TYPE_CHANNEL -> if (row.title != null) row.title else row.channelId

        Row.TYPE_CHANNEL_GROUP -> {
            // It can be renamed
            val group: ItemGroup? = channelGroupService.findChannelGroupById(row.channelGroupId)
            if (group != null) {
                group.title
            } else if (row.title != null) {
                row.title
            } else {
                row.channelGroupId
            }
        }

        else -> requireNotNull(context).getString(getHomeRowKindTitle(row.kind))
    }

    /**
     * The Context menu card of the User interface settings, in General (was in the General panel): the menus, each with its
     * items and their order (see MainUIData.MENU_VIDEOS...)
     */
    fun showContextMenuItems() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.context_menu),
            panel { appendContextMenuItemsRows(it) },
            null
        )
    }

    /**
     * The rows of the panel showContextMenuItems shows (see SettingsPanel)
     */
    fun appendContextMenuItemsRows(settingsPresenter: SettingsRows) {
        for (menu in arrayOf(
            intArrayOf(MainUIData.MENU_VIDEOS, R.string.context_menu_videos, R.string.context_menu_videos_desc),
            intArrayOf(MainUIData.MENU_SUBSCRIPTIONS, R.string.header_subscriptions, R.string.context_menu_subscriptions_desc),
            intArrayOf(MainUIData.MENU_HISTORY, R.string.header_history, 0),
            intArrayOf(MainUIData.MENU_PLAYLISTS, R.string.header_playlists, 0),
            intArrayOf(MainUIData.MENU_SIDEBAR, R.string.context_menu_sidebar, 0)
        )) {
            val title = requireNotNull(context).getString(menu[1])
            val description = if (menu[2] != 0) requireNotNull(context).getString(menu[2]) else null
            val contextMenu: OptionItem = UiOptionItem.from(title, description) { showContextMenu(menu[0], title) }
            // Opens a list: its rows are found by the settings search (see setPanel)
            contextMenu.updateMenu(true)
            contextMenu.updatePanel(panel { rows -> appendContextMenuRows(rows, menu[0]) })
            settingsPresenter.appendSingleButton(contextMenu)
        }
    }

    private fun showContextMenu(menu: Int, title: String) {
        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        appendContextMenuRows(dialog, menu)
        dialog.showDialog(title)
    }

    private fun appendContextMenuRows(dialog: SettingsRows, menu: Int) {
        dialog.appendSingleButton(
            UiOptionItem.menu(
                UiOptionItem.from(requireNotNull(context).getString(R.string.context_menu_items)) { showContextMenuItemsList(menu) }
            )
        )
        // In a menu itself: the settings search finds the row, not the items of its list (it looks one level down, see
        // SettingsCatalog)
        dialog.appendSingleButton(
            UiOptionItem.menu(
                UiOptionItem.from(requireNotNull(context).getString(R.string.context_menu_order)) { showContextMenuOrder(menu) }
            )
        )
    }

    private fun showContextMenuItemsList(menu: Int) {
        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        appendContextMenuItemsCategory(dialog, menu)
        dialog.showDialog()
    }

    /**
     * The enabled items of the menu put in order with the remote (see OptionCategory.reorderList). Read again each time it's opened.
     */
    private fun showContextMenuOrder(menu: Int) {
        val options = mutableListOf<OptionItem>()

        val menuNames = menuNames

        // The disabled ones come after them (see MainUIData.setMenuItemsOrder)
        for (menuItem in mainUIData.getMenuItemsOrdered(menu)) {
            val nameResId: Int? = menuNames[menuItem]

            if (nameResId != null && mainUIData.isMenuItemEnabled(menu, menuItem)) {
                options.add(UiOptionItem.from(requireNotNull(context).getString(nameResId), null, false, menuItem))
            }
        }

        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        dialog.appendReorderCategory(requireNotNull(context).getString(R.string.context_menu_order), options) { items ->
            val menuItems = mutableListOf<Long>()

            for (item in requireNotNull(items)) {
                menuItems.add(item.dataProp as Long)
            }

            mainUIData.setMenuItemsOrder(menu, menuItems)
        }
        dialog.showDialog()
    }

    private fun showCategory(titleResId: Int, panel: SettingsPanel) {
        AppDialogEntryPoint.from(context).showPanel(requireNotNull(context).getString(titleResId), panel, onFinish)
    }

    /**
     * The sections, then the subscription groups: unchecked, a group is out of the sidebar but kept
     */
    private fun appendEnabledSections(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val sections: Map<Int, Int> = sidebarService.defaultSectionsValue

        for (section in sections.entries) {
            val sectionResId = section.key
            val sectionId = section.value

            if (sectionId == MediaGroup.TYPE_SETTINGS) {
                continue
            }

            options.add(
                UiOptionItem.from(requireNotNull(context).getString(sectionResId), { optionItem ->
                    BrowseEntryPoint.from(context).enableSection(sectionId, optionItem.isSelected())
                }, sidebarService.isSectionPinned(sectionId))
            )
        }

        val groupOptions = mutableListOf<OptionItem>()

        for (group in channelGroupService.channelGroups) {
            if (group == null || group.id == null) {
                continue
            }

            val item: Video = Video.from(group)
            groupOptions.add(
                UiOptionItem.from(group.title) { optionItem ->
                    if (optionItem.isSelected()) {
                        BrowseEntryPoint.from(context).pinItem(item)
                    } else {
                        BrowseEntryPoint.from(context).unpinItem(item)
                    }
                }
            )
        }

        appendHomeRowsSection(options, R.string.subscription_groups, groupOptions)

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.side_panel_sections), options)
    }

    /**
     * Only the items the menu can have
     */
    private fun appendContextMenuItemsCategory(settingsPresenter: SettingsRows, menu: Int) {
        val options = mutableListOf<OptionItem>()

        val menuNames = menuNames

        for (menuItem in mainUIData.getMenuItemsOrdered(menu)) {
            val nameResId: Int? = menuNames[menuItem]

            if (nameResId == null) {
                continue
            }

            options.add(
                UiOptionItem.from(requireNotNull(context).getString(nameResId)) { optionItem ->
                    if (optionItem.isSelected()) {
                        mainUIData.setMenuItemEnabled(menu, menuItem)
                    } else {
                        mainUIData.setMenuItemDisabled(menu, menuItem)
                    }
                }
            )
        }

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.context_menu_items), options)
    }

    /**
     * First section, then the sections and pinned items in the order of the sidebar. First section is checked when the boot
     * section isn't in the sidebar too: it's booted to then (see BrowsePresenter.refreshSections).
     */
    private fun appendBootToSection(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val bootSectionId = sidebarService.bootSectionIdValue
        var isBootSectionShown = false

        for (item in sidebarService.pinnedItemsValue) {
            val title = getSectionTitle(item)

            if (title == null || (requireNotNull(item).sectionId == MediaGroup.TYPE_SETTINGS && !sidebarService.isSettingsSectionEnabled())) {
                continue
            }

            // As the section's id (see BrowsePresenter.createPinnedSection)
            val sectionId = if (requireNotNull(item).sectionId != -1) item.sectionId else item.ensureId()
            isBootSectionShown = isBootSectionShown or (sectionId == bootSectionId)

            options.add(
                UiOptionItem.from(title, { sidebarService.updateBootSectionId(sectionId) }, sectionId == bootSectionId)
            )
        }

        options.add(
            0,
            UiOptionItem.from(requireNotNull(context).getString(R.string.boot_to_first_section), {
                sidebarService.updateBootSectionId(SidebarService.BOOT_SECTION_FIRST)
            }, !isBootSectionShown)
        )

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.boot_to_section), options)
    }

    private val menuNames: Map<Long, Int>
        get() {
            val menuNames = HashMap<Long, Int>()
            menuNames[MainUIData.MENU_ITEM_MARK_AS_WATCHED] = R.string.mark_as_watched
            menuNames[MainUIData.MENU_ITEM_OPEN_CHANNEL] = R.string.open_channel
            menuNames[MainUIData.MENU_ITEM_CLEAR_HISTORY] = R.string.clear_history
            menuNames[MainUIData.MENU_ITEM_TOGGLE_HISTORY] = R.string.disable_history
            menuNames[MainUIData.MENU_ITEM_PLAYLIST_ORDER] = R.string.playlist_order
            menuNames[MainUIData.MENU_ITEM_PLAY_NEXT] = R.string.play_next
            menuNames[MainUIData.MENU_ITEM_ADD_TO_QUEUE] = R.string.add_remove_from_playback_queue
            menuNames[MainUIData.MENU_ITEM_SHOW_QUEUE] = R.string.action_playback_queue
            menuNames[MainUIData.MENU_ITEM_SUBSCRIBE] = R.string.subscribe_unsubscribe_from_channel
            menuNames[MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST] = R.string.add_delete_playlist
            menuNames[MainUIData.MENU_ITEM_CREATE_PLAYLIST] = R.string.create_playlist
            menuNames[MainUIData.MENU_ITEM_CREATE_LOCAL_PLAYLIST] = R.string.create_local_playlist
            menuNames[MainUIData.MENU_ITEM_RENAME_PLAYLIST] = R.string.rename_playlist
            menuNames[MainUIData.MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE] = R.string.copy_playlist_to_youtube
            menuNames[MainUIData.MENU_ITEM_MERGE_PLAYLIST] = R.string.merge_playlist
            menuNames[MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER] = R.string.add_remove_from_watch_later
            menuNames[MainUIData.MENU_ITEM_LIKE] = R.string.like_remove_like
            menuNames[MainUIData.MENU_ITEM_ADD_TO_NEW_PLAYLIST] = R.string.add_video_to_new_playlist
            menuNames[MainUIData.MENU_ITEM_ADD_TO_PLAYLIST] = R.string.dialog_add_to_playlist
            menuNames[MainUIData.MENU_ITEM_RECENT_PLAYLIST] = R.string.add_remove_from_recent_playlist
            menuNames[MainUIData.MENU_ITEM_PLAY_VIDEO] = R.string.play_video
            menuNames[MainUIData.MENU_ITEM_PLAY_VIDEO_INCOGNITO] = R.string.play_video_incognito
            menuNames[MainUIData.MENU_ITEM_PLAY_FROM_START] = R.string.play_from_start
            menuNames[MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO] = R.string.play_as_regular_video
            menuNames[MainUIData.MENU_ITEM_NOT_INTERESTED] = R.string.not_interested
            menuNames[MainUIData.MENU_ITEM_NOT_RECOMMEND_CHANNEL] = R.string.not_recommend_channel
            menuNames[MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY] = R.string.remove_from_history
            menuNames[MainUIData.MENU_ITEM_HIDE] = R.string.hide_local
            menuNames[MainUIData.MENU_ITEM_PIN_TO_SIDEBAR] = R.string.pin_unpin_from_sidebar
            menuNames[MainUIData.MENU_ITEM_ADD_TO_HOME_ROWS] = R.string.add_remove_from_home_rows
            menuNames[MainUIData.MENU_ITEM_SELECT_ACCOUNT] = R.string.dialog_account_list
            menuNames[MainUIData.MENU_ITEM_MOVE_SECTION_UP] = R.string.move_section_up
            menuNames[MainUIData.MENU_ITEM_MOVE_SECTION_DOWN] = R.string.move_section_down
            menuNames[MainUIData.MENU_ITEM_RENAME_SECTION] = R.string.rename_section
            menuNames[MainUIData.MENU_ITEM_OPEN_DESCRIPTION] = R.string.action_video_info
            menuNames[MainUIData.MENU_ITEM_OPEN_COMMENTS] = R.string.open_comments
            menuNames[MainUIData.MENU_ITEM_OPEN_PLAYLIST] = R.string.open_playlist
            menuNames[MainUIData.MENU_ITEM_SEARCH_PLAYLIST] = R.string.search_in_playlist
            // As the items are named in the menu and the section search dialog (see BrowsePresenter.getSectionSearchName)
            menuNames[MainUIData.MENU_ITEM_SEARCH_HISTORY] = R.string.search_box_history
            menuNames[MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS] = R.string.search_box_subscriptions
            menuNames[MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS] = R.string.search_box_my_videos
            menuNames[MainUIData.MENU_ITEM_BLOCK_CHANNEL] = R.string.dialog_block_channel
            menuNames[MainUIData.MENU_ITEM_REPORT_AI_CHANNEL] = R.string.report_ai_channel
            menuNames[MainUIData.MENU_ITEM_HIDE_KEYWORDS] = R.string.keyword_filter_hide_words
            menuNames[MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING] = R.string.exclude_channel_from_hiding
            menuNames[MainUIData.MENU_ITEM_REFRESH_SECTION] = R.string.refresh_section

            for (provider in ContextMenuManager(requireNotNull(context)).providersValue) {
                menuNames[provider.id] = provider.titleResId
            }

            return menuNames
        }

    private fun appendTopButtonsCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.settings_search, MainUIData.TOP_BUTTON_SEARCH),
            intArrayOf(R.string.settings_accounts, MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS)
        )) {
            options.add(
                UiOptionItem.from(requireNotNull(context).getString(pair[0]), { optionItem ->
                    if (optionItem.isSelected()) {
                        mainUIData.enableTopButton(pair[1])
                    } else {
                        mainUIData.disableTopButton(pair[1])
                    }
                }, mainUIData.isTopButtonEnabled(pair[1]))
            )
        }

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.settings_buttons_options), options)
    }

    private fun appendColorScheme(settingsPresenter: SettingsRows) {
        val colorSchemes: List<ColorScheme> = mainUIData.colorSchemes

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.color_scheme), fromColorSchemes(colorSchemes))
    }

    private fun fromColorSchemes(colorSchemes: List<ColorScheme>): List<OptionItem> {
        val styleOptions = mutableListOf<OptionItem>()

        for (colorScheme in colorSchemes) {
            val schemeOption: OptionItem = UiOptionItem.from(
                requireNotNull(context).getString(colorScheme.nameResId),
                // The screen behind the panel takes the new colors at once, the others as they come back (see MotherActivity).
                // Custom as any other: its theme, the default one until one is made (Customize theme, below the list).
                {
                    mainUIData.colorScheme = colorScheme
                    CoveBaseActivity.onThemePicked(requireNotNull(context))
                },
                colorScheme == mainUIData.colorScheme
            )
            // The modern settings page shows the schemes as tiles of their colors (see DialogPageView)
            schemeOption.updateSwatchId(colorScheme.id)
            styleOptions.add(schemeOption)
        }

        return styleOptions
    }

    private fun appendCardPreviews(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.option_disabled, MainUIData.CARD_PREVIEW_DISABLED),
            intArrayOf(R.string.card_preview_full, MainUIData.CARD_PREVIEW_FULL),
            intArrayOf(R.string.card_preview_muted, MainUIData.CARD_PREVIEW_MUTED)
        )) {
            options.add(
                UiOptionItem.from(requireNotNull(context).getString(pair[0]), {
                    mainUIData.cardPreviewType = pair[1]
                }, mainUIData.cardPreviewType == pair[1])
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.card_preview), options)
    }

    private fun appendCardStyle(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val autoScrolledTitle: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.card_auto_scrolled_title),
            { option -> mainUIData.isCardTextAutoScrollEnabled = option.isSelected() },
            mainUIData.isCardTextAutoScrollEnabled
        )

        val unlocalizedTitle: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.card_unlocalized_titles),
            { option -> mainUIData.isUnlocalizedTitlesEnabled = option.isSelected() },
            mainUIData.isUnlocalizedTitlesEnabled
        )

        val shortsDate: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.card_shorts_date),
            { option -> mainUIData.isShortsDateEnabled = option.isSelected() },
            mainUIData.isShortsDateEnabled
        )

        val roundedCardCorners: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.rounded_card_corners),
            { option ->
                if (option.isSelected()) {
                    mainUIData.enableUiTweak(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
                } else {
                    mainUIData.disableUiTweak(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
                }
                restartApp = true
            },
            mainUIData.isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
        )

        options.add(autoScrolledTitle)
        options.add(unlocalizedTitle)
        options.add(shortsDate)
        options.add(roundedCardCorners)

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.cards_style), options)
    }

    private fun appendCardTitleLines(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (linesNum in intArrayOf(1, 2, 3, 4)) {
            options.add(
                UiOptionItem.from(
                    String.format("%s", linesNum),
                    { mainUIData.cardTitleLinesNum = linesNum },
                    linesNum == mainUIData.cardTitleLinesNum
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.card_title_lines_num), options)
    }

    private fun appendThumbSource(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.thumb_quality_default, ClickbaitRemover.THUMB_QUALITY_DEFAULT),
            intArrayOf(R.string.thumb_quality_start, ClickbaitRemover.THUMB_QUALITY_START),
            intArrayOf(R.string.thumb_quality_middle, ClickbaitRemover.THUMB_QUALITY_MIDDLE),
            intArrayOf(R.string.thumb_quality_end, ClickbaitRemover.THUMB_QUALITY_END)
        )) {
            options.add(
                UiOptionItem.from(
                    requireNotNull(context).getString(pair[0]),
                    { mainUIData.thumbQuality = pair[1] },
                    mainUIData.thumbQuality == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.card_content), options)
    }

    private fun appendChannelSortingCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.sorting_last_viewed, MainUIData.CHANNEL_SORTING_LAST_VIEWED),
            intArrayOf(R.string.sorting_alphabetically, MainUIData.CHANNEL_SORTING_NAME),
            intArrayOf(R.string.sorting_by_new_content, MainUIData.CHANNEL_SORTING_NEW_CONTENT)
        )) {
            options.add(
                UiOptionItem.from(requireNotNull(context).getString(pair[0]), {
                    mainUIData.channelCategorySorting = pair[1]
                    BrowseEntryPoint.from(context).updateChannelSorting()
                }, mainUIData.channelCategorySorting == pair[1])
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.channels_section_sorting), options)
    }

    /**
     * By title, so that they don't move around, or as YouTube gives them, the latest edited first (see BrowsePresenter.updatePlaylistsStyle)
     */
    private fun appendPlaylistsSortingCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.sorting_alphabetically, MainUIData.PLAYLISTS_SORTING_NAME),
            intArrayOf(R.string.sorting_last_edited, MainUIData.PLAYLISTS_SORTING_LAST_EDITED)
        )) {
            options.add(
                UiOptionItem.from(requireNotNull(context).getString(pair[0]), {
                    mainUIData.playlistsSorting = pair[1]
                    BrowseEntryPoint.from(context).updatePlaylistsStyle()
                }, mainUIData.playlistsSorting == pair[1])
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.playlists_section_sorting), options)
    }

    /**
     * By title, so that they don't move around, or as YouTube gives them, the latest edited first (see AppDialogUtil.createPlaylistOptions)
     */
    private fun appendAddToPlaylistSortingCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.sorting_alphabetically, MainUIData.ADD_TO_PLAYLIST_SORTING_NAME),
            intArrayOf(R.string.sorting_last_edited, MainUIData.ADD_TO_PLAYLIST_SORTING_LAST_EDITED)
        )) {
            options.add(
                UiOptionItem.from(requireNotNull(context).getString(pair[0]), {
                    mainUIData.addToPlaylistSorting = pair[1]
                }, mainUIData.addToPlaylistSorting == pair[1])
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.add_to_playlist_sorting), options)
    }

    private fun appendPlaylistsCategoryStyle(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.playlists_style_grid, MainUIData.PLAYLISTS_STYLE_GRID),
            intArrayOf(R.string.playlists_style_rows, MainUIData.PLAYLISTS_STYLE_ROWS)
        )) {
            options.add(
                UiOptionItem.from(requireNotNull(context).getString(pair[0]), {
                    mainUIData.playlistsStyle = pair[1]
                    BrowseEntryPoint.from(context).updatePlaylistsStyle()
                }, mainUIData.playlistsStyle == pair[1])
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.playlists_style), options)
    }

    private fun appendScaleUI(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (scale in floatArrayOf(0.4f, 0.5f, 0.6f, 0.65f, 0.7f, 0.75f, 0.8f, 0.85f, 0.9f, 0.95f, 1.0f, 1.05f, 1.1f, 1.15f, 1.2f, 1.25f, 1.3f, 1.35f, 1.4f)) {
            options.add(
                UiOptionItem.from(
                    String.format("%sx", scale),
                    {
                        mainUIData.uiScale = scale
                        restartApp = true
                    },
                    Helpers.floatEquals(scale, mainUIData.uiScale)
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.scale_ui), options)
    }

    private fun appendCardTextScrollSpeed(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (factor in floatArrayOf(1f, 1.5f, 2f, 2.5f, 3f, 3.5f, 4f, 4.5f, 5f, 5.5f, 6f, 6.5f, 7f, 7.5f, 8f)) {
            options.add(
                UiOptionItem.from(
                    String.format("%sx", Helpers.formatFloat(factor.toDouble())),
                    { mainUIData.cardTextScrollSpeed = factor },
                    Helpers.floatEquals(factor, mainUIData.cardTextScrollSpeed)
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.card_text_scroll_factor), options)
    }

    private fun appendVideoGridScale(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (scale in floatArrayOf(0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.25f, 1.3f, 1.35f, 1.4f, 1.5f)) {
            options.add(
                UiOptionItem.from(
                    String.format("%sx", scale),
                    {
                        mainUIData.videoGridScale = scale
                        restartApp = true
                    },
                    Helpers.floatEquals(scale, mainUIData.videoGridScale)
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.video_grid_scale), options)
    }

    private fun appendMiscCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.card_unlocalized_titles),
                { option ->
                    mainUIData.isUnlocalizedTitlesEnabled = option.isSelected()
                    deArrowData.isReplaceTitlesEnabled = false
                },
                mainUIData.isUnlocalizedTitlesEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.fullscreen_mode),
                { option ->
                    generalData.isFullscreenModeEnabled = option.isSelected()
                    restartApp = true
                },
                generalData.isFullscreenModeEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.pinned_channel_rows),
                { optionItem ->
                    mainUIData.isPinnedChannelRowsEnabled = optionItem.isSelected()
                    restartApp = true
                },
                mainUIData.isPinnedChannelRowsEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.playlists_rows),
                { optionItem ->
                    mainUIData.playlistsStyle = if (optionItem.isSelected()) MainUIData.PLAYLISTS_STYLE_ROWS else MainUIData.PLAYLISTS_STYLE_GRID
                    BrowseEntryPoint.from(context).updatePlaylistsStyle()
                },
                mainUIData.playlistsStyle == MainUIData.PLAYLISTS_STYLE_ROWS
            )
        )

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.settings_misc_options), options)
    }

    companion object {
        private fun getHomeRowKindTitle(kind: Int): Int = when (kind) {
            MediaGroup.ROW_KIND_RECOMMENDED -> R.string.recommended
            MediaGroup.ROW_KIND_RECENTLY_UPLOADED -> R.string.recently_uploaded
            MediaGroup.ROW_KIND_CONTINUE_WATCHING -> R.string.continue_watching
            MediaGroup.ROW_KIND_WATCH_LATER -> R.string.watch_later
            MediaGroup.ROW_KIND_SHOWS -> R.string.shows
            MediaGroup.ROW_KIND_TOP_CHANNELS -> R.string.top_channels
            MediaGroup.ROW_KIND_SEARCH_TOPICS -> R.string.explore_topics
            MediaGroup.ROW_KIND_SHORTS -> R.string.header_shorts
            else -> R.string.home_rows_other
        }
    }
}

private fun panel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
