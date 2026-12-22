package com.campsite1191.cove.config.presenters.settings

import com.campsite1191.cove.di.GeneralDataEntryPoint

import com.campsite1191.cove.di.PlayerDataEntryPoint

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.NetworkData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.NetworkDataEntryPoint
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.config.prefs.ProxyConfig
import com.campsite1191.cove.config.prefs.ProxyType
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.di.MainUIDataEntryPoint

class GeneralSettingsPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val mGeneralData: GeneralData = GeneralDataEntryPoint.from(context)
    private val mPlayerData: PlayerData = PlayerDataEntryPoint.from(context)
    private val mPlayerTweaksData: PlayerTweaksData = PlayerTweaksData.instance(context)
    private val mMainUIData: MainUIData = MainUIDataEntryPoint.from(context)
    private val mMediaServiceData: MediaServiceData = MediaServiceData.instance()
    private val mNetworkData: NetworkData = NetworkDataEntryPoint.from(context)
    private var mRestartApp = false
    private val mOnFinish = Runnable {
        if (mRestartApp) {
            mRestartApp = false
            MessageHelpers.showLongMessage(context, R.string.msg_restart_app)
        }
    }

    /**
     * The Background playback card of the System settings, in General (was in the General panel)
     */
    fun showBackgroundPlayback() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.category_background_playback),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendBackgroundPlaybackRows(rows)
                }
            },
            mOnFinish
        )
    }

    /**
     * The rows of the panel showBackgroundPlayback shows (see SettingsPanel)
     */
    fun appendBackgroundPlaybackRows(settingsPresenter: SettingsRows) {
        appendBackgroundPlaybackCategory(settingsPresenter)
    }

    /**
     * The Network settings card of the System settings, in General (was in the General panel)
     */
    fun showNetwork() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.network_settings),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendNetworkRows(rows)
                }
            },
            mOnFinish
        )
    }

    /**
     * The rows of the panel showNetwork shows (see SettingsPanel)
     */
    fun appendNetworkRows(settingsPresenter: SettingsRows) {
        appendInternetCensorship(settingsPresenter)
    }

    /**
     * The History card of the System settings, in General (was in the General panel)
     */
    fun showHistory() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.header_history),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendHistoryRows(rows)
                }
            },
            mOnFinish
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
            context!!.getString(R.string.api_keys),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendApiKeysRows(rows)
                }
            },
            mOnFinish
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
            context!!.getString(R.string.settings_misc_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendMiscRows(rows)
                }
            },
            mOnFinish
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
            context!!.getString(R.string.child_mode),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendChildModeRows(rows)
                }
            },
            mOnFinish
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
            context!!.getString(R.string.settings_remember_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendRememberRows(rows)
                }
            },
            mOnFinish
        )
    }

    /**
     * The rows of the panel showRemember shows (see SettingsPanel)
     */
    fun appendRememberRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.remember_position_subscriptions),
                { option -> mGeneralData.setRememberSubscriptionsPositionEnabled(option.isSelected()) },
                mGeneralData.isRememberSubscriptionsPositionEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.remember_position_pinned),
                { option -> mGeneralData.setRememberPinnedPositionEnabled(option.isSelected()) },
                mGeneralData.isRememberPinnedPositionEnabled()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_remember_options), options)
    }

    /**
     * The Disable options card of the System settings, in General (was in the General panel)
     */
    fun showDisable() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_disable_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendDisableRows(rows)
                }
            },
            mOnFinish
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
                context!!.getString(R.string.disable_ok_long_press),
                context!!.getString(R.string.disable_ok_long_press_desc),
                { option -> mGeneralData.setOkButtonLongPressDisabled(option.isSelected()) },
                mGeneralData.isOkButtonLongPressDisabled()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_disable_options), options)
    }

    /**
     * The Exit from options card of the System settings, in General (was in the General panel): one list, the app exit opens from it
     */
    fun showExit() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_exit_options),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@GeneralSettingsPresenter.appendExitRows(rows)
                }
            },
            mOnFinish
        )
    }

    /**
     * The rows of the panel showExit shows (see SettingsPanel)
     */
    fun appendExitRows(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val appExit: OptionItem = UiOptionItem.from(context!!.getString(R.string.app_exit_shortcut)) { showAppExitMenu() }
        // Opens a list: its rows are found by the settings search (see setPanel)
        appExit.setMenu(true)
        appExit.setPanel(settingsPanel { rows -> appendAppExitCategory(rows) })
        options.add(appExit)

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_exit_shortcut) + ": " + context!!.getString(R.string.app_double_back_exit),
                { option -> mGeneralData.setPlayerExitShortcut(if (option.isSelected()) GeneralData.EXIT_DOUBLE_BACK else GeneralData.EXIT_SINGLE_BACK) },
                mGeneralData.playerExitShortcut == GeneralData.EXIT_DOUBLE_BACK
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.search_exit_shortcut) + ": " + context!!.getString(R.string.app_double_back_exit),
                { option -> mGeneralData.setSearchExitShortcut(if (option.isSelected()) GeneralData.EXIT_DOUBLE_BACK else GeneralData.EXIT_SINGLE_BACK) },
                mGeneralData.searchExitShortcut == GeneralData.EXIT_DOUBLE_BACK
            )
        )

        val title = context!!.getString(R.string.settings_exit_options)
        settingsPresenter.appendToggleCategory(title, options)
    }

    private fun showAppExitMenu() {
        val settingsPresenter: AppDialogPresenter = AppDialogEntryPoint.from(context)

        appendAppExitCategory(settingsPresenter)

        settingsPresenter.showDialog(context!!.getString(R.string.app_exit_shortcut))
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
                    context!!.getString(pair[0]),
                    { mGeneralData.setAppExitShortcut(pair[1]) },
                    mGeneralData.appExitShortcut == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.app_exit_shortcut), options)
    }

    private fun appendBackgroundPlaybackCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createBackgroundPlaybackCategory(context!!, mPlayerData, mGeneralData)
        settingsPresenter.appendRadioCategory(category.title, category.options)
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
                    context!!.getString(pair[0]),
                    { getServiceManager().applyHistoryState(context, pair[1]) },
                    mGeneralData.getHistoryState() == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.header_history), options)
    }

    private fun appendChildModeCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.child_mode),
                context!!.getString(R.string.child_mode_desc),
                { option ->
                    if (option.isSelected()) {
                        AppDialogUtil.showConfirmationDialog(
                            context!!,
                            context!!.getString(R.string.lost_setting_warning),
                            Runnable { enableChildMode(true) },
                            Runnable { AppDialogEntryPoint.from(context).closeDialog() }
                        )
                    } else {
                        enableChildMode(false)
                        AppDialogEntryPoint.from(context).closeDialog()
                    }
                },
                mGeneralData.isChildModeEnabled
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.child_mode), options)
    }

    private fun appendMiscCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.return_to_launcher),
                { option -> mGeneralData.setReturnToLauncherEnabled(option.isSelected()) },
                mGeneralData.isReturnToLauncherEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.select_channel_section),
                { option -> mGeneralData.setSelectChannelSectionEnabled(option.isSelected()) },
                mGeneralData.isSelectChannelSectionEnabled()
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.settings_misc_options), options)
    }

    private fun appendDataApiKeySwitch(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.data_api_key),
                { option ->
                    if (option.isSelected()) {
                        showDataApiKeyDialog(AppDialogEntryPoint.from(context))
                    } else {
                        mMediaServiceData.dataApiKey = null
                    }
                },
                mMediaServiceData.dataApiKey != null
            )
        )
    }

    /**
     * Opens the key in the editor: the switch can only enter a new key or remove the current one
     */
    private fun appendDataApiKeyButton(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(context!!.getString(R.string.data_api_key_change)) {
                showDataApiKeyDialog(AppDialogEntryPoint.from(context))
            }
        )
    }

    private fun appendInternetCensorship(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        appendConscrypt(settingsPresenter, options)

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.network_settings), options)

        appendProxy(settingsPresenter)
    }

    private fun appendConscrypt(settingsPresenter: SettingsRows, options: MutableList<OptionItem>) {
        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.enable_conscrypt),
                context!!.getString(R.string.enable_conscrypt_desc),
                { option ->
                    mNetworkData.setConscryptEnabled(option.isSelected())
                    mRestartApp = true
                },
                mNetworkData.isConscryptEnabled()
            )
        )
    }

    /**
     * The proxy: what it is (none, HTTP or SOCKS5) and where it is. Its login rows are menus, each opening an edit dialog.
     */
    private fun appendProxy(settingsPresenter: SettingsRows) {
        val proxyConfig = mNetworkData.getProxyConfig()

        val typeOptions = mutableListOf<OptionItem>()
        for (pair in arrayOf(
            intArrayOf(R.string.proxy_none, -1),
            intArrayOf(R.string.proxy_http, ProxyType.HTTP.ordinal),
            intArrayOf(R.string.proxy_socks5, ProxyType.SOCKS5.ordinal)
        )) {
            val typeIndex = pair[1]
            typeOptions.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    {
                        val config = mNetworkData.getProxyConfig()
                        updateProxyConfig(
                            if (typeIndex < 0) config.copy(isEnabled = false)
                            else config.copy(isEnabled = true, type = ProxyType.values()[typeIndex])
                        )
                    },
                    if (typeIndex < 0) !proxyConfig.isEnabled
                    else proxyConfig.isEnabled && proxyConfig.type.ordinal == typeIndex
                )
            )
        }
        settingsPresenter.appendRadioCategory(context!!.getString(R.string.proxy_type), typeOptions)

        val editOptions = mutableListOf<OptionItem>()
        appendProxyEditOption(editOptions, R.string.proxy_host, proxyConfig.host) { showProxyHostDialog() }
        appendProxyEditOption(editOptions, R.string.proxy_port, if (proxyConfig.port > 0) proxyConfig.port.toString() else "") { showProxyPortDialog() }
        appendProxyEditOption(editOptions, R.string.proxy_username, proxyConfig.username) { showProxyUsernameDialog() }
        appendProxyEditOption(editOptions, R.string.proxy_password, if (proxyConfig.password.isNotEmpty()) PASSWORD_MASK else "") { showProxyPasswordDialog() }

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.proxy_server), editOptions)
    }

    /**
     * A row that shows the value and opens its dialog when selected (a menu of a list: not a switch)
     */
    private fun appendProxyEditOption(options: MutableList<OptionItem>, titleRes: Int, value: String, onClick: () -> Unit) {
        val shownValue = value.ifEmpty { context!!.getString(R.string.proxy_not_set) }
        val item = UiOptionItem.from(context!!.getString(titleRes) + ": " + shownValue) { onClick() }
        item.setMenu(true)
        options.add(item)
    }

    private fun showProxyHostDialog() {
        val config = mNetworkData.getProxyConfig()

        SimpleEditDialog.showUrl(
            context,
            context!!.getString(R.string.proxy_host),
            context!!.getString(R.string.proxy_host_hint),
            config.host
        ) { newValue ->
            updateProxyConfig(config.copy(host = newValue.trim()))
            true
        }
    }

    private fun showProxyPortDialog() {
        val config = mNetworkData.getProxyConfig()

        SimpleEditDialog.show(
            context,
            context!!.getString(R.string.proxy_port),
            context!!.getString(R.string.proxy_port_hint),
            if (config.port > 0) config.port.toString() else ""
        ) { newValue ->
            val port = newValue.trim().toIntOrNull()

            if (port == null || port !in 1..65535) {
                MessageHelpers.showMessage(context, R.string.proxy_invalid_port)
                false
            } else {
                updateProxyConfig(config.copy(port = port))
                true
            }
        }
    }

    private fun showProxyUsernameDialog() {
        val config = mNetworkData.getProxyConfig()

        SimpleEditDialog.showOptional(
            context,
            context!!.getString(R.string.proxy_username),
            context!!.getString(R.string.proxy_username_hint),
            config.username
        ) { newValue ->
            updateProxyConfig(config.copy(username = newValue.trim()))
            true
        }
    }

    private fun showProxyPasswordDialog() {
        val config = mNetworkData.getProxyConfig()

        SimpleEditDialog.showPasswordOptional(
            context,
            context!!.getString(R.string.proxy_password),
            context!!.getString(R.string.proxy_password_hint),
            config.password
        ) { newValue ->
            updateProxyConfig(config.copy(password = newValue))
            true
        }
    }

    /**
     * Saved now: the WebViews take it at once, the OkHttp client and Cronet's engine at the next start
     */
    private fun updateProxyConfig(config: ProxyConfig) {
        mNetworkData.setProxyConfig(config)
        mRestartApp = true
    }

    private fun enableChildMode(enable: Boolean) {
        mGeneralData.setChildModeEnabled(enable)

        val playerButtons = PlayerTweaksData.PLAYER_BUTTON_PLAY_PAUSE or PlayerTweaksData.PLAYER_BUTTON_NEXT or PlayerTweaksData.PLAYER_BUTTON_PREVIOUS or
            PlayerTweaksData.PLAYER_BUTTON_DISLIKE or PlayerTweaksData.PLAYER_BUTTON_LIKE or
            PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL or PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE or PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL or
            PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED or PlayerTweaksData.PLAYER_BUTTON_SUBTITLES or
            PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST
        val menuItems = MainUIData.MENU_ITEM_SHOW_QUEUE or MainUIData.MENU_ITEM_ADD_TO_QUEUE or MainUIData.MENU_ITEM_PLAY_NEXT or
            MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST

        val tweaksData: PlayerTweaksData = PlayerTweaksData.instance(context!!)
        val searchData: SearchData = SearchData.instance(context!!)

        // Remove all
        mMainUIData.setTopButtonDisabled(Int.MAX_VALUE)
        tweaksData.setPlayerButtonDisabled(Long.MAX_VALUE)
        mMainUIData.setAllMenuItemsDisabled()
        BrowseEntryPoint.from(context).enableAllSections(false)
        searchData.isPopularSearchesDisabled = true

        if (enable) {
            // apply child tweaks. No top buttons: no search and no other account (see NavigateTitleView)
            tweaksData.setPlayerButtonEnabled(playerButtons.toLong())
            mMainUIData.setMenuItemsEnabled(menuItems)
            mPlayerData.setPlaybackMode(PlayerConstants.PLAYBACK_MODE_LIST)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_HISTORY, true)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_USER_PLAYLISTS, true)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_SUBSCRIPTIONS, true)
            BrowseEntryPoint.from(context).enableSection(MediaGroup.TYPE_CHANNEL_UPLOADS, true)
        } else {
            // apply default tweaks
            mMainUIData.setTopButtonEnabled(MainUIData.TOP_BUTTON_DEFAULT)
            tweaksData.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_DEFAULT)
            mMainUIData.setDefaultMenuItemsEnabled()
            BrowseEntryPoint.from(context).enableAllSections(true)
            // Each one is enabled again at its default index in a shorter list (see SidebarService.enableSection), so they're out of order
            BrowseEntryPoint.from(context).sortSectionsByDefault()
            tweaksData.setSuggestionsDisabled(false)
            mPlayerData.setPlaybackMode(PlayerConstants.PLAYBACK_MODE_ALL)
            searchData.isPopularSearchesDisabled = false
        }
    }

    private fun showDataApiKeyDialog(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.closeDialog()
        SimpleEditDialog.show(
            context,
            context!!.getString(R.string.data_api_key),
            context!!.getString(R.string.data_api_key_hint),
            mMediaServiceData.dataApiKey
        ) { newValue ->
            mMediaServiceData.dataApiKey = newValue
            checkDataApiKey(mMediaServiceData.dataApiKey)
            true
        }
    }

    private fun checkDataApiKey(key: String?) {
        if (key == null) {
            return
        }

        val context = context!!

        Coroutines.execute(
            getMediaItemService().checkDataApiKeyObserve(key),
            { reason ->
                MessageHelpers.showLongMessage(
                    context,
                    if (reason!!.isEmpty()) context.getString(R.string.data_api_key_works)
                    else context.getString(R.string.data_api_key_fails, reason)
                )
            },
            { error -> MessageHelpers.showLongMessage(context, context.getString(R.string.data_api_key_fails, error!!.message)) }
        )
    }

    companion object {
        // Shown for a password that's set: it isn't shown itself
        private const val PASSWORD_MASK = "••••"

        @JvmStatic
        fun instance(context: Context): GeneralSettingsPresenter = GeneralSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
