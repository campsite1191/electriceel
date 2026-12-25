package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.DuplicatesData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.HideContentData
import com.campsite1191.cove.config.prefs.OpenedVideosData
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Hide content card of the Content Filtering settings (was a part of General)
 */
@Singleton
class HideContentSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val filteringSettingsPresenter: FilteringSettingsPresenter,
    private val appDialogPresenter: AppDialogPresenter,
    override val generalData: GeneralData,
    private val hideContentData: HideContentData,
    private val channelGroupFilterData: ChannelGroupFilterData,
    private val duplicatesData: DuplicatesData,
    private val openedVideosData: OpenedVideosData,
    private val keywordFilterSettingsPresenter: KeywordFilterSettingsPresenter,
    private val oldVideosSettingsPresenter: OldVideosSettingsPresenter
) : BasePresenter<Void>(context) {
    // Still a legacy singleton: MediaServiceData isn't in the Hilt graph yet
    private val mediaServiceData: MediaServiceData = MediaServiceData.instance

    /**
     * A submenu per kind of content
     */
    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_unwanted_content),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(presenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()
        options.add(createMenuItem(R.string.header_shorts, { showShortsMenu() }, settingsPanel { rows -> appendShortsMenuRows(rows) }))
        options.add(createMenuItem(R.string.hide_content_mixes, { showMixesMenu() }, settingsPanel { rows -> appendMixesMenuRows(rows) }))
        options.add(createMenuItem(R.string.hide_content_stations, { showStationsMenu() }, settingsPanel { rows -> appendStationsMenuRows(rows) }))
        options.add(createMenuItem(R.string.hide_content_watched, { showWatchedMenu() }, settingsPanel { rows -> appendWatchedMenuRows(rows) }))
        options.add(createMenuItem(R.string.hide_content_upcoming, { showUpcomingMenu() }, settingsPanel { rows -> appendUpcomingMenuRows(rows) }))
        options.add(createMenuItem(R.string.hide_content_duplicates, { showDuplicatesMenu() }, settingsPanel { rows -> appendDuplicatesMenuRows(rows) }))
        options.add(createMenuItem(R.string.subscribed_channels, { showSubscribedChannelsMenu() }, settingsPanel { rows -> appendSubscribedChannelsMenuRows(rows) }))
        options.add(createMenuItem(R.string.subscription_groups, { showChannelGroupsMenu() }, settingsPanel { rows -> appendChannelGroupsMenuRows(rows) }))
        options.add(
            createMenuItem(
                R.string.hide_old_videos,
                {
                    // The card's context localizes the panel it opens (see BasePresenter.context)
                    oldVideosSettingsPresenter.context = context
                    oldVideosSettingsPresenter.show()
                },
                settingsPanel { rows ->
                    oldVideosSettingsPresenter.context = context
                    oldVideosSettingsPresenter.appendRows(rows)
                }
            )
        )
        options.add(
            createMenuItem(
                R.string.keyword_filtering,
                {
                    // The card's context localizes the panel it opens (see BasePresenter.context)
                    keywordFilterSettingsPresenter.context = context
                    keywordFilterSettingsPresenter.show()
                },
                settingsPanel { rows ->
                    keywordFilterSettingsPresenter.context = context
                    keywordFilterSettingsPresenter.appendRows(rows)
                }
            )
        )

        val categories = createMenuItem(R.string.hide_content_categories, { showCategoriesMenu() }, settingsPanel { rows -> appendCategoriesMenuRows(rows) })
        options.add(categories)
        filteringSettingsPresenter.appendCategoriesKeyNote(categories, options)

        val title = requireNotNull(context).getString(R.string.hide_unwanted_content)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * With the quick toggle enabled, its button on the main screen turns the other options off and on, as they're set
     */
    private fun showShortsMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.header_shorts),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendShortsMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showShortsMenu shows (see SettingsPanel)
     */
    private fun appendShortsMenuRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val quickToggle: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.quick_toggle),
            { option ->
                if (option.isSelected()) {
                    // Starts on: the options apply as before
                    hideContentData.applyShortsQuickToggleHiding(true)
                }

                hideContentData.applyShortsQuickToggleEnabled(option.isSelected())
            },
            mediaServiceData.isShortsQuickToggleEnabled()
        )
        quickToggle.updateToggle(true)
        options.add(quickToggle)

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.hide_shorts_everywhere),
                { option ->
                    hideContentData.updateContentHidden(MediaServiceData.CONTENT_SHORTS_ALL, option.isSelected())
                    BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_SHORTS, !option.isSelected())
                },
                mediaServiceData.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_ALL)
            )
        )
        options.add(createContentItem(R.string.hide_shorts, MediaServiceData.CONTENT_SHORTS_SUBSCRIPTIONS))
        options.add(createContentItem(R.string.hide_shorts_from_search, MediaServiceData.CONTENT_SHORTS_SEARCH))
        options.add(createContentItem(R.string.hide_shorts_from_home, MediaServiceData.CONTENT_SHORTS_HOME))
        options.add(createContentItem(R.string.hide_shorts_channel, MediaServiceData.CONTENT_SHORTS_CHANNEL))
        // History's row of shorts (see ContentService.getHistoryRows): History is the grid of its videos instead
        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.hide_shorts_history),
                { option ->
                    hideContentData.updateContentHidden(MediaServiceData.CONTENT_SHORTS_HISTORY_ROW, option.isSelected())
                    // History without its Videos/Shorts toggle, or with it again
                    BrowseEntryPoint.from(context).updateKindSections()
                },
                mediaServiceData.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_HISTORY_ROW)
            )
        )
        options.add(createContentItem(R.string.hide_shorts_from_sports, MediaServiceData.CONTENT_SHORTS_SPORTS))
        options.add(createContentItem(R.string.hide_shorts_from_live, MediaServiceData.CONTENT_SHORTS_LIVE))
        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.hide_shorts_from_my_videos),
                { option ->
                    hideContentData.updateContentHidden(MediaServiceData.CONTENT_SHORTS_MY_VIDEOS, option.isSelected())
                    // My videos without its Videos/Shorts toggle, or with it again
                    BrowseEntryPoint.from(context).updateKindSections()
                },
                mediaServiceData.isContentHiddenInSettings(MediaServiceData.CONTENT_SHORTS_MY_VIDEOS)
            )
        )
        options.add(createContentItem(R.string.hide_shorts_from_gaming, MediaServiceData.CONTENT_SHORTS_GAMING))
        options.add(createContentItem(R.string.hide_shorts_from_news, MediaServiceData.CONTENT_SHORTS_NEWS))
        options.add(createContentItem(R.string.hide_shorts_from_music, MediaServiceData.CONTENT_SHORTS_MUSIC))

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.header_shorts), options)
    }

    private fun showMixesMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_mixes),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendMixesMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showMixesMenu shows (see SettingsPanel)
     */
    private fun appendMixesMenuRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(createContentItem(R.string.hide_mixes, MediaServiceData.CONTENT_MIXES))

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_mixes), options)
    }

    /**
     * The live streams YouTube marks "STATION" (e.g. an artist's station, a "24/7" radio), in every section as the mixes
     */
    private fun showStationsMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_stations),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendStationsMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showStationsMenu shows (see SettingsPanel)
     */
    private fun appendStationsMenuRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(createContentItem(R.string.hide_stations, MediaServiceData.CONTENT_STATIONS))

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_stations), options)
    }

    /**
     * With the quick toggle enabled, its button on the main screen turns the other options off and on, as they're set. But for
     * Notifications: it removes the notification on YouTube once the video is played, which the toggle couldn't bring back.
     */
    private fun showWatchedMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_watched),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendWatchedMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showWatchedMenu shows (see SettingsPanel)
     */
    private fun appendWatchedMenuRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val quickToggle: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.quick_toggle),
            { option ->
                if (option.isSelected()) {
                    // Starts on: the options apply as before
                    hideContentData.applyWatchedQuickToggleHiding(true)
                }

                hideContentData.applyWatchedQuickToggleEnabled(option.isSelected())
            },
            mediaServiceData.isWatchedQuickToggleEnabled()
        )
        quickToggle.updateToggle(true)
        options.add(quickToggle)

        options.add(createContentItem(R.string.hide_watched_from_home, MediaServiceData.CONTENT_WATCHED_HOME))
        options.add(createContentItem(R.string.hide_watched_from_subscriptions, MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS))
        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.hide_watched_from_notifications),
                { option -> generalData.isHideWatchedFromNotificationsEnabled = option.isSelected() },
                generalData.isHideWatchedFromNotificationsEnabled
            )
        )
        val channelGroups: ChannelGroupFilterData = channelGroupFilterData
        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.hide_watched_from_subscription_groups),
                { option -> channelGroups.applyWatchedHidden(option.isSelected()) },
                channelGroups.isWatchedHidden()
            )
        )
        val openedVideos = openedVideosData
        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.hide_opened_videos),
                requireNotNull(context).getString(R.string.hide_opened_videos_desc),
                { option -> openedVideos.isHidden = option.isSelected() },
                openedVideos.isHidden
            )
        )

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_watched), options)
    }

    private fun showUpcomingMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_upcoming),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendUpcomingMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showUpcomingMenu shows (see SettingsPanel)
     */
    private fun appendUpcomingMenuRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(createContentItem(R.string.hide_upcoming, MediaServiceData.CONTENT_UPCOMING_SUBSCRIPTIONS))
        options.add(createContentItem(R.string.hide_upcoming_home, MediaServiceData.CONTENT_UPCOMING_HOME))
        options.add(createContentItem(R.string.hide_upcoming_channel, MediaServiceData.CONTENT_UPCOMING_CHANNEL))

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_upcoming), options)
    }

    /**
     * The sections of rows from the feeds (see DuplicatesData), in the sidebar's order
     */
    private fun showDuplicatesMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_duplicates),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendDuplicatesMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showDuplicatesMenu shows (see SettingsPanel)
     */
    private fun appendDuplicatesMenuRows(rows: SettingsRows) {
        val data: DuplicatesData = duplicatesData
        val options = mutableListOf<OptionItem>()

        for (section in sidebarService.defaultSectionsValue.entries) {
            val sectionId = section.value

            if (!DuplicatesData.isSupportedSection(sectionId)) {
                continue
            }

            options.add(
                UiOptionItem.from(
                    requireNotNull(context).getString(section.key),
                    { option -> data.setSectionEnabled(sectionId, option.isSelected()) },
                    data.isSectionEnabled(sectionId)
                )
            )
        }

        val note = UiOptionItem.from(requireNotNull(context).getString(R.string.hide_content_duplicates_desc))
        note.updateNote(true)
        options.add(note)

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_duplicates), options)
    }

    /**
     * The areas every subscribed channel is hidden from (see ChannelGroupFilterData.isSupportedSubscribedArea), in the sidebar's order
     */
    private fun showSubscribedChannelsMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.subscribed_channels),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendSubscribedChannelsMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showSubscribedChannelsMenu shows (see SettingsPanel)
     */
    private fun appendSubscribedChannelsMenuRows(rows: SettingsRows) {
        val data: ChannelGroupFilterData = channelGroupFilterData
        val options = mutableListOf<OptionItem>()

        for (section in sidebarService.defaultSectionsValue.entries) {
            val sectionId = section.value

            if (ChannelGroupFilterData.isSupportedSubscribedArea(sectionId)) {
                options.add(
                    UiOptionItem.from(
                        requireNotNull(context).getString(section.key),
                        { option -> data.setSubscribedHidden(sectionId, option.isSelected()) },
                        data.isSubscribedHidden(sectionId)
                    )
                )
            }
        }

        val note = UiOptionItem.from(requireNotNull(context).getString(R.string.hide_content_subscribed_channels_desc))
        note.updateNote(true)
        options.add(note)

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.subscribed_channels), options)
    }

    /**
     * The areas the channels of the subscription groups are hidden from (see ChannelGroupFilterData), in the sidebar's order,
     * the Subscriptions row of Home after Home
     */
    private fun showChannelGroupsMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.subscription_groups),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendChannelGroupsMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showChannelGroupsMenu shows (see SettingsPanel)
     */
    private fun appendChannelGroupsMenuRows(rows: SettingsRows) {
        val data: ChannelGroupFilterData = channelGroupFilterData
        val options = mutableListOf<OptionItem>()

        for (section in sidebarService.defaultSectionsValue.entries) {
            val sectionId = section.value

            if (!ChannelGroupFilterData.isSupportedArea(sectionId)) {
                continue
            }

            options.add(createChannelGroupAreaItem(data, section.key, sectionId))

            if (sectionId == MediaGroup.TYPE_HOME) {
                options.add(
                    createChannelGroupAreaItem(
                        data,
                        R.string.hide_content_channel_groups_subscriptions_row,
                        ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW
                    )
                )
            }
        }

        val note = UiOptionItem.from(requireNotNull(context).getString(R.string.hide_content_channel_groups_desc))
        note.updateNote(true)
        options.add(note)

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.subscription_groups), options)
    }

    private fun createChannelGroupAreaItem(data: ChannelGroupFilterData, titleResId: Int, area: Int): OptionItem = UiOptionItem.from(
        requireNotNull(context).getString(titleResId),
        { option -> data.setHidden(area, option.isSelected()) },
        data.isHidden(area)
    )

    /**
     * The non-gaming videos of Gaming. The categories of Home are marked or hidden in Hide or mark content (see FilteringSettingsPresenter).
     * Only with the user's own Data API key (see VideoCategoryManager).
     */
    private fun showCategoriesMenu() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_content_categories),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@HideContentSettingsPresenter.appendCategoriesMenuRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the menu showCategoriesMenu shows (see SettingsPanel)
     */
    private fun appendCategoriesMenuRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(createContentItem(R.string.hide_non_gaming_from_gaming, MediaServiceData.CONTENT_NON_GAMING_GAMING))

        rows.appendCheckedCategory(requireNotNull(context).getString(R.string.hide_content_categories), options)
    }

    /**
     * @param content one of MediaServiceData.CONTENT_*
     */
    private fun createContentItem(titleResId: Int, content: Int): OptionItem = UiOptionItem.from(
        requireNotNull(context).getString(titleResId),
        { option -> hideContentData.updateContentHidden(content, option.isSelected()) },
        mediaServiceData.isContentHiddenInSettings(content)
    )

    /**
     * @param panel the rows of the menu, for the settings search
     */
    private fun createMenuItem(titleResId: Int, onSelect: Runnable, panel: SettingsPanel): OptionItem {
        val item = UiOptionItem.from(requireNotNull(context).getString(titleResId)) { onSelect.run() }
        item.updateMenu(true)
        item.updatePanel(panel)
        return item
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
