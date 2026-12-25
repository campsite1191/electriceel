package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeneralSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    override val generalData: GeneralData,
    private val playerData: PlayerData,
    override val playerTweaksData: PlayerTweaksData,
    override val mainUIData: MainUIData,
    override val searchData: SearchData
) : BasePresenter<Void>(context) {
    private val mediaServiceData: MediaServiceData = MediaServiceData.instance
    private val onFinish = {}

    /**
     * The History card of the System settings, in General (was in the General panel)
     */
    fun showHistory() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.header_history),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendHistoryRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showHistory shows (see SettingsPanel)
     */
    fun appendHistoryRows(settingsPresenter: SettingsRows) {
        appendHistoryCategory(settingsPresenter)
    }

    /**
     * The API keys card of the System settings, in General (was in the General panel)
     */
    fun showApiKeys() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.api_keys),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendApiKeysRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showApiKeys shows (see SettingsPanel)
     */
    fun appendApiKeysRows(settingsPresenter: SettingsRows) {
        appendDataApiKeySwitch(settingsPresenter)
        appendDataApiKeyButton(settingsPresenter)
    }

    /**
     * The Misc options card of the System settings, in General (was Misc in the General panel)
     */
    fun showMisc() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_misc_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendMiscRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showMisc shows (see SettingsPanel)
     */
    fun appendMiscRows(settingsPresenter: SettingsRows) {
        appendMiscCategory(settingsPresenter)
    }

    /**
     * The Child mode card of the System settings, in General (was in Misc options)
     */
    fun showChildMode() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.child_mode),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendChildModeRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showChildMode shows (see SettingsPanel)
     */
    fun appendChildModeRows(settingsPresenter: SettingsRows) {
        appendChildModeCategory(settingsPresenter)
    }

    /**
     * The Remember options card of the System settings, in General (was in the General panel)
     */
    fun showRemember() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_remember_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendRememberRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showRemember shows (see SettingsPanel)
     */
    fun appendRememberRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.remember_position_subscriptions),
                { option -> generalData.isRememberSubscriptionsPositionEnabled = option.isSelected() },
                generalData.isRememberSubscriptionsPositionEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.remember_position_pinned),
                { option -> generalData.isRememberPinnedPositionEnabled = option.isSelected() },
                generalData.isRememberPinnedPositionEnabled
            )
        )

        rows.appendToggleCategory(requireNotNull(context).getString(R.string.settings_remember_options), options)
    }

    /**
     * The Disable options card of the System settings, in General (was in the General panel)
     */
    fun showDisable() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_disable_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendDisableRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showDisable shows (see SettingsPanel)
     */
    fun appendDisableRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        // Disable long press on buggy controllers.
        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.disable_ok_long_press),
                requireNotNull(context).getString(R.string.disable_ok_long_press_desc),
                { option -> generalData.isOkButtonLongPressDisabled = option.isSelected() },
                generalData.isOkButtonLongPressDisabled
            )
        )

        rows.appendToggleCategory(requireNotNull(context).getString(R.string.settings_disable_options), options)
    }

    /**
     * The Exit from options card of the System settings, in General (was in the General panel): one list, the app exit opens from it
     */
    fun showExit() {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.settings_exit_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendExitRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel showExit shows (see SettingsPanel)
     */
    fun appendExitRows(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val appExit: OptionItem = UiOptionItem.from(requireNotNull(context).getString(R.string.app_exit_shortcut)) { showAppExitMenu() }
        // Opens a list: its rows are found by the settings search (see setPanel)
        appExit.updateMenu(true)
        appExit.updatePanel(settingsPanel { rows -> appendAppExitCategory(rows) })
        options.add(appExit)

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.player_exit_shortcut) + ": " + requireNotNull(context).getString(R.string.app_double_back_exit),
                { option -> generalData.playerExitShortcut = if (option.isSelected()) GeneralData.EXIT_DOUBLE_BACK else GeneralData.EXIT_SINGLE_BACK },
                generalData.playerExitShortcut == GeneralData.EXIT_DOUBLE_BACK
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.search_exit_shortcut) + ": " + requireNotNull(context).getString(R.string.app_double_back_exit),
                { option -> generalData.searchExitShortcut = if (option.isSelected()) GeneralData.EXIT_DOUBLE_BACK else GeneralData.EXIT_SINGLE_BACK },
                generalData.searchExitShortcut == GeneralData.EXIT_DOUBLE_BACK
            )
        )

        val title = requireNotNull(context).getString(R.string.settings_exit_options)
        settingsPresenter.appendToggleCategory(title, options)
    }

    private fun showAppExitMenu() {
        val settingsPresenter: AppDialogPresenter = AppDialogEntryPoint.from(context)

        appendAppExitCategory(settingsPresenter)

        settingsPresenter.showDialog(requireNotNull(context).getString(R.string.app_exit_shortcut))
    }

    private fun appendAppExitCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.app_exit_none, GeneralData.EXIT_NONE),
            intArrayOf(R.string.app_double_back_exit, GeneralData.EXIT_DOUBLE_BACK),
            intArrayOf(R.string.app_single_back_exit, GeneralData.EXIT_SINGLE_BACK)
        )) {
            options.add(
                UiOptionItem.from(
                    requireNotNull(context).getString(pair[0]),
                    { generalData.appExitShortcut = pair[1] },
                    generalData.appExitShortcut == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.app_exit_shortcut), options)
    }

    private fun appendHistoryCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.auto_history, GeneralData.HISTORY_AUTO),
            intArrayOf(R.string.enable_history, GeneralData.HISTORY_ENABLED),
            intArrayOf(R.string.disable_history_local, GeneralData.HISTORY_DISABLED),
            intArrayOf(R.string.disable_history_global, GeneralData.HISTORY_PAUSED)
        )) {
            options.add(
                UiOptionItem.from(
                    requireNotNull(context).getString(pair[0]),
                    { serviceManager.applyHistoryState(context, pair[1]) },
                    generalData.historyState == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.header_history), options)
    }

    private fun appendChildModeCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.child_mode),
                requireNotNull(context).getString(R.string.child_mode_desc),
                { option ->
                    if (option.isSelected()) {
                        AppDialogUtil.showConfirmationDialog(
                            requireNotNull(context),
                            requireNotNull(context).getString(R.string.lost_setting_warning),
                            { enableChildMode(true) },
                            { AppDialogEntryPoint.from(context).closeDialog() }
                        )
                    } else {
                        enableChildMode(false)
                        AppDialogEntryPoint.from(context).closeDialog()
                    }
                },
                generalData.isChildModeEnabled
            )
        )

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.child_mode), options)
    }

    private fun appendMiscCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.return_to_launcher),
                { option -> generalData.isReturnToLauncherEnabled = option.isSelected() },
                generalData.isReturnToLauncherEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.select_channel_section),
                { option -> generalData.isSelectChannelSectionEnabled = option.isSelected() },
                generalData.isSelectChannelSectionEnabled
            )
        )

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.settings_misc_options), options)
    }

    private fun appendDataApiKeySwitch(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.data_api_key),
                { option ->
                    if (option.isSelected()) {
                        showDataApiKeyDialog(AppDialogEntryPoint.from(context))
                    } else {
                        mediaServiceData.dataApiKey = null
                    }
                },
                mediaServiceData.dataApiKey != null
            )
        )
    }

    /**
     * Opens the key in the editor: the switch can only enter a new key or remove the current one
     */
    private fun appendDataApiKeyButton(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(requireNotNull(context).getString(R.string.data_api_key_change)) {
                showDataApiKeyDialog(AppDialogEntryPoint.from(context))
            }
        )
    }

    private fun enableChildMode(enable: Boolean) {
        generalData.isChildModeEnabled = enable

        val playerButtons = PlayerTweaksData.PLAYER_BUTTON_PLAY_PAUSE or PlayerTweaksData.PLAYER_BUTTON_NEXT or PlayerTweaksData.PLAYER_BUTTON_PREVIOUS or
            PlayerTweaksData.PLAYER_BUTTON_DISLIKE or PlayerTweaksData.PLAYER_BUTTON_LIKE or
            PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL or PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE or PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL or
            PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED or PlayerTweaksData.PLAYER_BUTTON_SUBTITLES or
            PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST
        val menuItems = MainUIData.MENU_ITEM_SHOW_QUEUE or MainUIData.MENU_ITEM_ADD_TO_QUEUE or MainUIData.MENU_ITEM_PLAY_NEXT or
            MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST

        // Remove all
        mainUIData.disableTopButton(Int.MAX_VALUE)
        playerTweaksData.disablePlayerButtons(Long.MAX_VALUE)
        mainUIData.setAllMenuItemsDisabled()
        BrowseEntryPoint.from(context).enableAllSections(false)
        searchData.isPopularSearchesDisabled = true

        if (enable) {
            // apply child tweaks. No top buttons: no search and no other account (see NavigateTitleView)
            playerTweaksData.enablePlayerButtons(playerButtons.toLong())
            mainUIData.enableMenuItems(menuItems)
            playerData.playbackMode = PlayerConstants.PLAYBACK_MODE_LIST
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_HISTORY, true)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_USER_PLAYLISTS, true)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_SUBSCRIPTIONS, true)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_CHANNEL_UPLOADS, true)
        } else {
            // apply default tweaks
            mainUIData.enableTopButton(MainUIData.TOP_BUTTON_DEFAULT)
            playerTweaksData.enablePlayerButtons(PlayerTweaksData.PLAYER_BUTTON_DEFAULT)
            mainUIData.setDefaultMenuItemsEnabled()
            BrowseEntryPoint.from(context).enableAllSections(true)
            // Each one is enabled again at its default index in a shorter list (see SidebarService.enableSection), so they're out of order
            BrowseEntryPoint.from(context).sortSectionsByDefault()
            playerTweaksData.isSuggestionsDisabled = false
            playerData.playbackMode = PlayerConstants.PLAYBACK_MODE_ALL
            searchData.isPopularSearchesDisabled = false
        }
    }

    private fun showDataApiKeyDialog(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.closeDialog()
        SimpleEditDialog.show(
            context,
            requireNotNull(context).getString(R.string.data_api_key),
            requireNotNull(context).getString(R.string.data_api_key_hint),
            mediaServiceData.dataApiKey
        ) { newValue ->
            mediaServiceData.dataApiKey = newValue
            checkDataApiKey(mediaServiceData.dataApiKey)
            true
        }
    }

    private fun checkDataApiKey(key: String?) {
        if (key == null) {
            return
        }

        val context = requireNotNull(context)

        Coroutines.execute(
            mediaItemService.checkDataApiKeyObserve(key),
            { reason ->
                MessageHelpers.showLongMessage(
                    context,
                    if (requireNotNull(reason).isEmpty()) {
                        context.getString(R.string.data_api_key_works)
                    } else {
                        context.getString(R.string.data_api_key_fails, reason)
                    }
                )
            },
            { error -> MessageHelpers.showLongMessage(context, context.getString(R.string.data_api_key_fails, requireNotNull(error).message)) }
        )
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
