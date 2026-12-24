package com.campsite1191.cove.config.presenters.settings

import android.annotation.SuppressLint
import android.content.Context
import android.util.Pair
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.EndScreenData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.InfoCardData
import com.campsite1191.cove.config.prefs.MusicAutoplayData
import com.campsite1191.cove.config.prefs.PlayerButtons
import com.campsite1191.cove.config.prefs.PlayerClockData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.manager.VideoCategoryManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.exoplayer.other.TunnelingFallback
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.service.SidebarService
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val playerData: PlayerData,
    private val playerTweaksData: PlayerTweaksData,
    private val searchData: SearchData,
    private val generalData: GeneralData,
    private val sidebarService: SidebarService,
    private val endScreenData: EndScreenData,
    private val infoCardData: InfoCardData,
    private val playerClockData: PlayerClockData,
    private val musicAutoplayData: MusicAutoplayData
) : BasePresenter<Void>(context) {
    private val mediaServiceData: MediaServiceData = MediaServiceData.instance()
    private var restartApp = false
    private val onFinish = Runnable {
        if (restartApp) {
            restartApp = false
            MessageHelpers.showLongMessage(context, R.string.msg_restart_app)
        }
    }

    /**
     * The Playback mode card of the Player settings, in General (was in the General panel)
     */
    fun showPlaybackMode() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.action_repeat_mode),
            panel { appendPlaybackModeRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showPlaybackMode shows (see SettingsPanel)
     */
    fun appendPlaybackModeRows(rows: SettingsRows) {
        appendPlaybackModeCategory(rows)
    }

    /**
     * The Music autoplay card of the Player settings, in General. Plays on from a music video where the playback mode stops.
     */
    fun showMusicAutoplay() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.music_autoplay),
            panel { appendMusicAutoplayRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showMusicAutoplay shows (see SettingsPanel)
     */
    fun appendMusicAutoplayRows(rows: SettingsRows) {
        appendMusicAutoplayCategory(rows)
    }

    /**
     * The Network engine card of the Player settings, in General (was in the General panel)
     */
    fun showNetworkEngine() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.player_network_stack),
            panel { appendNetworkEngineRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showNetworkEngine shows (see SettingsPanel)
     */
    fun appendNetworkEngineRows(rows: SettingsRows) {
        appendNetworkEngineCategory(rows)
    }

    /**
     * The YouTube clients' order card of the Player settings, in General: the clients are tried in turn to get the formats of a
     * video, until one plays
     */
    fun showClientOrder() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.client_order),
            panel { appendClientOrderRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showClientOrder shows (see SettingsPanel)
     */
    fun appendClientOrderRows(rows: SettingsRows) {
        appendClientOrderCategory(rows)
    }

    /**
     * The Auto-hide UI card of the Player settings, in General (was in the General panel)
     */
    fun showUIAutoHide() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.player_ui_hide_behavior),
            panel { appendUIAutoHideRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showUIAutoHide shows (see SettingsPanel)
     */
    fun appendUIAutoHideRows(rows: SettingsRows) {
        appendUIAutoHideCategory(rows)
        appendSeekUIAutoHideCategory(rows)
    }

    /**
     * The Pixel ratio card of the Player settings, in General (was in the General panel)
     */
    fun showPixelRatio() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.player_pixel_ratio),
            panel { appendPixelRatioRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showPixelRatio shows (see SettingsPanel)
     */
    fun appendPixelRatioRows(rows: SettingsRows) {
        appendPixelRatioCategory(rows)
    }

    /**
     * The Time options card of the Player settings, in General: the time of the controls bar (was in Show options) and the top
     * right corner clocks (were in the Time options of the User interface)
     */
    fun showTime() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_time_options),
            panel { appendTimeRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showTime shows (see SettingsPanel)
     */
    fun appendTimeRows(rows: SettingsRows) {
        appendEndingTimeCategory(rows)
        appendCornerClocksRows(rows)
    }

    /**
     * The Video card of the Player settings (was in General)
     */
    fun showVideo() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_video),
            panel { appendVideoRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showVideo shows (see SettingsPanel)
     */
    fun appendVideoRows(settingsPresenter: SettingsRows) {
        appendVideoBufferCategory(settingsPresenter)
        appendMinVideoHeightCategory(settingsPresenter)
        appendVideoSpeedCategory(settingsPresenter)
    }

    /**
     * The Audio card of the Player settings (was in General and its Misc)
     */
    fun showAudio() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_audio),
            panel { appendAudioRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showAudio shows (see SettingsPanel)
     */
    fun appendAudioRows(settingsPresenter: SettingsRows) {
        appendAudioLanguageCategory(settingsPresenter)
        appendAudioDelayCategory(settingsPresenter)
        appendMasterVolumeCategory(settingsPresenter)
        appendAudioOptionsCategory(settingsPresenter)
    }

    /**
     * The Show options card of the Player settings: what the controls show (was in General and its Misc)
     */
    fun showShows() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_show_options),
            panel { appendShowsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showShows shows (see SettingsPanel)
     */
    fun appendShowsRows(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        // No clock and quality info options: the controls show neither (see PlaybackTransportRowPresenter)

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_ui_on_next),
                { option -> playerTweaksData.setPlayerUiOnNextEnabled(option.isSelected()) },
                playerTweaksData.isPlayerUiOnNextEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_likes_count),
                { option -> playerTweaksData.setLikesCounterEnabled(option.isSelected()) },
                playerTweaksData.isLikesCounterEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_show_tooltips),
                { option -> playerData.setTooltipsEnabled(option.isSelected()) },
                playerData.isTooltipsEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.real_channel_icon),
                { option -> playerTweaksData.setRealChannelIconEnabled(option.isSelected()) },
                playerTweaksData.isRealChannelIconEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_end_screen),
                context!!.getString(R.string.player_end_screen_desc),
                { option -> endScreenData.isShowEnabled = option.isSelected() },
                endScreenData.isShowEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_info_cards),
                context!!.getString(R.string.player_info_cards_desc),
                { option -> infoCardData.isShowEnabled = option.isSelected() },
                infoCardData.isShowEnabled
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.settings_show_options), options)
    }

    /**
     * The Place to the left card of the Player settings, in General: chat and comments on the left (was in Misc)
     */
    fun showPlaces() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_places),
            panel { appendPlacesRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showPlaces shows (see SettingsPanel)
     */
    fun appendPlacesRows(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.place_chat_left),
                { option -> playerTweaksData.setChatPlacedLeft(option.isSelected()) },
                playerTweaksData.isChatPlacedLeft
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.place_comments_left),
                { option -> playerTweaksData.setCommentsPlacedLeft(option.isSelected()) },
                playerTweaksData.isCommentsPlacedLeft
            )
        )

        val title = context!!.getString(R.string.settings_places)
        settingsPresenter.appendToggleCategory(title, options)
    }

    /**
     * The Disable options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showDisables() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_disable_options),
            panel { appendDisablesRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showDisables shows (see SettingsPanel)
     */
    fun appendDisablesRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_disable_suggestions),
                { option -> playerTweaksData.setSuggestionsDisabled(option.isSelected()) },
                playerTweaksData.isSuggestionsDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.playback_notifications_fix),
                context!!.getString(R.string.playback_notifications_fix_desc),
                { option -> playerTweaksData.setPlaybackNotificationsDisabled(option.isSelected()) },
                playerTweaksData.isPlaybackNotificationsDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_network_error_fixing),
                context!!.getString(R.string.disable_network_error_fixing_desc),
                { option -> playerTweaksData.setNetworkErrorFixingDisabled(option.isSelected()) },
                playerTweaksData.isNetworkErrorFixingDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_stream_buffer),
                context!!.getString(R.string.disable_stream_buffer_desc),
                { option -> playerTweaksData.setBufferOnStreamsDisabled(option.isSelected()) },
                playerTweaksData.isBufferOnStreamsDisabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_vsync),
                context!!.getString(R.string.disable_vsync_desc),
                { option -> playerTweaksData.setSnappingToVsyncDisabled(option.isSelected()) },
                playerTweaksData.isSnappingToVsyncDisabled()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_disable_options), options)
    }

    /**
     * The Unlock options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showUnlocks() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_unlock_options),
            panel { appendUnlocksRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showUnlocks shows (see SettingsPanel)
     */
    fun appendUnlocksRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.unlock_all_formats),
                context!!.getString(R.string.unlock_all_formats_desc),
                { option -> playerTweaksData.setAllFormatsUnlocked(option.isSelected()) },
                playerTweaksData.isAllFormatsUnlocked()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_unlock_options), options)
    }

    /**
     * The Frame options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showFrameDrops() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_frame_options),
            panel { appendFrameDropsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showFrameDrops shows (see SettingsPanel)
     */
    fun appendFrameDropsRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.amlogic_fix),
                context!!.getString(R.string.amlogic_fix_desc),
                { option -> playerTweaksData.setAmlogicFixEnabled(option.isSelected()) },
                playerTweaksData.isAmlogicFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.amazon_frame_drop_fix),
                context!!.getString(R.string.amazon_frame_drop_fix_desc),
                { option -> playerTweaksData.setAmazonFrameDropFixEnabled(option.isSelected()) },
                playerTweaksData.isAmazonFrameDropFixEnabled()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_frame_options), options)
    }

    /**
     * The Fix options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showFixes() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_fix_options),
            panel { appendFixesRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showFixes shows (see SettingsPanel)
     */
    fun appendFixesRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        // Oculus Quest fix: back button not closing the activity
        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.oculus_quest_fix),
                { option ->
                    playerTweaksData.setOculusQuestFixEnabled(option.isSelected())
                    restartApp = true
                },
                playerTweaksData.isOculusQuestFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.ambilight_ratio_fix),
                context!!.getString(R.string.ambilight_ratio_fix_desc),
                { option ->
                    playerTweaksData.setTextureViewEnabled(option.isSelected())
                    if (option.isSelected()) {
                        // Tunneled playback works only with SurfaceView
                        playerTweaksData.setTunneledPlaybackEnabled(false)
                    }
                },
                playerTweaksData.isTextureViewEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.live_stream_fix),
                context!!.getString(R.string.live_stream_fix_desc),
                { option ->
                    playerTweaksData.setHlsStreamsForced(option.isSelected())
                },
                playerTweaksData.isHlsStreamsForced()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.live_stream_fix_4k),
                context!!.getString(R.string.live_stream_fix_4k_desc),
                { option ->
                    playerTweaksData.setDashUrlStreamsForced(option.isSelected())
                },
                playerTweaksData.isDashUrlStreamsForced()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.fix_empty_subs_and_channels),
                { option -> mediaServiceData.isLegacyUIEnabled = option.isSelected() },
                mediaServiceData.isLegacyUIEnabled
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_fix_options), options)
    }

    /**
     * The Button options card of the Player settings, in General: the player buttons and what OK does (was in General)
     */
    fun showButtons() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_button_options),
            panel { appendButtonsRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showButtons shows (see SettingsPanel)
     */
    fun appendButtonsRows(settingsPresenter: SettingsRows) {
        appendPlayerButtonsCategory(settingsPresenter)
        appendPlayerButtonsOrderButton(settingsPresenter)
        appendOKButtonCategory(settingsPresenter)
    }

    /**
     * The Misc options card of the Player settings, in General (was Misc in General)
     */
    fun showMisc() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_misc_options),
            panel { appendMiscRows(it) },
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
     * The Developer options card of the Player settings, in General (was Developer options in General)
     */
    fun showDeveloper() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.player_tweaks),
            panel { appendDeveloperRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showDeveloper shows (see SettingsPanel)
     */
    fun appendDeveloperRows(settingsPresenter: SettingsRows) {
        appendDeveloperCategory(settingsPresenter)
    }

    /**
     * The Seek options card of the Player settings (was in General and its Misc)
     */
    fun showSeeks() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.settings_seek_options),
            panel { appendSeeksRows(it) },
            onFinish
        )
    }

    /**
     * The rows of the panel showSeeks shows (see SettingsPanel)
     */
    fun appendSeeksRows(settingsPresenter: SettingsRows) {
        appendSeekTypeCategory(settingsPresenter)
        appendSeekingPreviewCategory(settingsPresenter)
        AppDialogUtil.appendSeekIntervalDialogItems(context!!, settingsPresenter, playerData, false)

        // A switch right in the list
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_number_key_seek),
                { option -> playerData.setNumberKeySeekEnabled(option.isSelected()) },
                playerData.isNumberKeySeekEnabled
            )
        )
    }

    private fun appendAudioOptionsCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_audio_focus),
                { option -> playerTweaksData.setAudioFocusEnabled(option.isSelected()) },
                playerTweaksData.isAudioFocusEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_auto_volume),
                { option -> playerTweaksData.setPlayerAutoVolumeEnabled(option.isSelected()) },
                playerTweaksData.isPlayerAutoVolumeEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_time_stretching),
                context!!.getString(R.string.player_time_stretching_desc),
                { option -> playerTweaksData.setAudioTimeStretchingEnabled(option.isSelected()) },
                playerTweaksData.isAudioTimeStretchingEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.audio_sync_fix),
                context!!.getString(R.string.audio_sync_fix_desc),
                { option -> playerTweaksData.setAudioSyncFixEnabled(option.isSelected()) },
                playerTweaksData.isAudioSyncFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.unlock_high_bitrate_audio_formats),
                { option -> playerTweaksData.setUnsafeAudioFormatsEnabled(option.isSelected()) },
                playerTweaksData.isUnsafeAudioFormatsEnabled()
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.settings_audio), options)
    }

    private fun appendOKButtonCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_only_ui),
                { playerData.setOKButtonBehavior(PlayerData.OK_ONLY_UI) },
                playerData.getOKButtonBehavior() == PlayerData.OK_ONLY_UI
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_ui_and_pause),
                { playerData.setOKButtonBehavior(PlayerData.OK_UI_AND_PAUSE) },
                playerData.getOKButtonBehavior() == PlayerData.OK_UI_AND_PAUSE
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_only_pause),
                { playerData.setOKButtonBehavior(PlayerData.OK_ONLY_PAUSE) },
                playerData.getOKButtonBehavior() == PlayerData.OK_ONLY_PAUSE
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_toggle_speed),
                { playerData.setOKButtonBehavior(PlayerData.OK_TOGGLE_SPEED) },
                playerData.getOKButtonBehavior() == PlayerData.OK_TOGGLE_SPEED
            )
        )

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_ok_button_behavior), options)
    }

    @SuppressLint("StringFormatMatches")
    private fun appendUIAutoHideCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.option_never),
                { playerData.setUiHideTimeoutSec(PlayerData.AUTO_HIDE_NEVER) },
                playerData.uiHideTimeoutSec == PlayerData.AUTO_HIDE_NEVER
            )
        )

        for (i in 1..15) {
            val timeoutSec = i
            options.add(
                UiOptionItem.from(
                    context!!.getString(R.string.ui_hide_timeout_sec, i),
                    { playerData.setUiHideTimeoutSec(timeoutSec) },
                    playerData.uiHideTimeoutSec == i
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_ui_hide_behavior), options)
    }

    /**
     * The seek bar and its preview, on the screen alone while the arrows seek (see PlayerUI#isSeekUiShown): a timeout of their
     * own, in fractions of a second, so they can go sooner than the controls (#177)
     */
    private fun appendSeekUIAutoHideCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()
        val timeoutMs = playerData.seekUiHideTimeoutMs

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.seek_ui_hide_same_as_controls),
                { playerData.setSeekUiHideTimeoutMs(PlayerData.SEEK_UI_HIDE_SAME_AS_CONTROLS) },
                timeoutMs == PlayerData.SEEK_UI_HIDE_SAME_AS_CONTROLS
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.option_never),
                { playerData.setSeekUiHideTimeoutMs(PlayerData.AUTO_HIDE_NEVER) },
                timeoutMs == PlayerData.AUTO_HIDE_NEVER
            )
        )

        // In the app's language: 0.25 or 0,25
        val seconds: NumberFormat = NumberFormat.getNumberInstance(Locale.getDefault())
        seconds.setMaximumFractionDigits(2)

        val timeoutsMs = Helpers.range(PlayerData.SEEK_UI_HIDE_STEP_MS, PlayerData.SEEK_UI_HIDE_MAX_MS, PlayerData.SEEK_UI_HIDE_STEP_MS)

        for (optionMs in timeoutsMs) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(R.string.ui_hide_timeout_sec, seconds.format(optionMs / 1_000.0)),
                    { playerData.setSeekUiHideTimeoutMs(optionMs) },
                    timeoutMs == optionMs
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_seek_ui_hide_behavior), options)
    }

    private fun appendVideoBufferCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createVideoBufferCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    private fun appendMinVideoHeightCategory(settingsPresenter: SettingsRows) {
        settingsPresenter.appendCategory(AppDialogUtil.createMinVideoHeightCategory(context!!))
    }

    private fun appendAudioLanguageCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createAudioLanguageCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    private fun appendAudioDelayCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createAudioDelayCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    private fun appendMasterVolumeCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createAudioVolumeCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    private fun appendSeekingPreviewCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.player_seek_preview_none, PlayerData.SEEK_PREVIEW_NONE),
            intArrayOf(R.string.player_seek_preview_single, PlayerData.SEEK_PREVIEW_SINGLE),
            intArrayOf(R.string.player_seek_preview_carousel_slow, PlayerData.SEEK_PREVIEW_CAROUSEL_SLOW),
            intArrayOf(R.string.player_seek_preview_carousel_fast, PlayerData.SEEK_PREVIEW_CAROUSEL_FAST)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { playerData.setSeekPreviewMode(pair[1]) },
                    playerData.seekPreviewMode == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_seek_preview), options)
    }

    private fun appendRememberSpeedCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createRememberSpeedCategory(context!!)

        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendVideoSpeedCategory(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.menu(
                UiOptionItem.from(context!!.getString(R.string.video_speed)) {
                    val settingsPresenter2: AppDialogPresenter = AppDialogEntryPoint.from(context)
                    settingsPresenter2.appendCategory(AppDialogUtil.createSpeedListCategory(context!!, null))
                    settingsPresenter2.appendCategory(AppDialogUtil.createRememberSpeedCategory(context!!))
                    settingsPresenter2.appendCategory(AppDialogUtil.createSpeedMiscCategory(context!!))
                    settingsPresenter2.showDialog(context!!.getString(R.string.video_speed))
                }
            )
        )
    }

    private fun appendPlayerButtonsCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (button in longArrayOf(
            PlayerTweaksData.PLAYER_BUTTON_AFR.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_SOUND_OFF.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_AUDIO_ONLY.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_CHAT.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_VIDEO_INFO.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_CLOCKS.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_SEARCH.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_SUBTITLES.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_SUBSCRIBE.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_LIKE.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_DISLIKE.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_PLAY_PAUSE.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_REPEAT_MODE.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_NEXT.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_PREVIOUS.toLong(),
            PlayerTweaksData.PLAYER_BUTTON_HIGH_QUALITY.toLong()
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(PlayerButtons.getTitle(button)),
                    { optionItem ->
                        if (optionItem.isSelected()) {
                            playerTweaksData.setPlayerButtonEnabled(button)
                        } else {
                            playerTweaksData.setPlayerButtonDisabled(button)
                        }
                    },
                    playerTweaksData.isPlayerButtonEnabled(button)
                )
            )
        }

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.player_buttons), options)
    }

    private fun appendPlayerButtonsOrderButton(settingsPresenter: SettingsRows) {
        val order: OptionItem = UiOptionItem.from(context!!.getString(R.string.player_buttons_order)) { showPlayerButtonsOrder() }
        // Opens a list: its items are found by the settings search (see setPanel)
        order.setMenu(true)
        order.setPanel(panel { appendPlayerButtonsOrderRows(it) })
        settingsPresenter.appendSingleButton(order)
    }

    /**
     * The buttons that are on put in order with the remote (see OptionCategory.reorderList), a list for each row of the player of
     * the skin: each player has its own order (see PlayerButtons). Read again each time it's opened.
     */
    private fun showPlayerButtonsOrder() {
        val dialog: AppDialogPresenter = AppDialogEntryPoint.from(context)
        appendPlayerButtonsOrderRows(dialog)
        dialog.showDialog(context!!.getString(R.string.player_buttons_order))
    }

    private fun appendPlayerButtonsOrderRows(dialog: SettingsRows) {
        val player = PlayerButtons.PLAYER_MODERN
        val order: List<Long> = playerTweaksData.getPlayerButtonsOrder(player)

        for (row in PlayerButtons.getRows(player)) {
            val options = mutableListOf<OptionItem>()

            // The ones off keep their places between the others (see PlayerTweaksData.setPlayerButtonsOrder)
            for (button in order) {
                if (row.buttons.contains(button) && playerTweaksData.isPlayerButtonEnabled(button)) {
                    options.add(UiOptionItem.from(context!!.getString(PlayerButtons.getTitle(button)), null, false, button))
                }
            }

            // None of the row's buttons is on
            if (options.isEmpty()) {
                continue
            }

            dialog.appendReorderCategory(context!!.getString(row.titleResId), options) { items ->
                val buttons = mutableListOf<Long>()

                for (item in items!!) {
                    buttons.add(item.getData() as Long)
                }

                playerTweaksData.setPlayerButtonsOrder(player, buttons)
            }
        }
    }

    private fun appendSeekTypeCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_seek_regular),
                {
                    playerData.setSeekConfirmPauseEnabled(false)
                    playerData.setSeekConfirmPlayEnabled(false)
                },
                !playerData.isSeekConfirmPauseEnabled && !playerData.isSeekConfirmPlayEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_seek_confirmation_pause),
                {
                    playerData.setSeekConfirmPauseEnabled(true)
                    playerData.setSeekConfirmPlayEnabled(false)
                },
                playerData.isSeekConfirmPauseEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_seek_confirmation_play),
                {
                    playerData.setSeekConfirmPauseEnabled(false)
                    playerData.setSeekConfirmPlayEnabled(true)
                },
                playerData.isSeekConfirmPlayEnabled
            )
        )

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_seek_type), options)
    }

    private fun appendEndingTimeCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.option_disabled),
                {
                    playerData.setRemainingTimeEnabled(false)
                    playerData.setEndingTimeEnabled(false)
                },
                !playerData.isRemainingTimeEnabled && !playerData.isEndingTimeEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_show_remaining_time),
                {
                    playerData.setRemainingTimeEnabled(true)
                    playerData.setEndingTimeEnabled(false)
                },
                playerData.isRemainingTimeEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_show_ending_time),
                {
                    playerData.setEndingTimeEnabled(true)
                    playerData.setRemainingTimeEnabled(false)
                },
                playerData.isEndingTimeEnabled
            )
        )

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_show_ending_time), options)
    }

    /**
     * The clock and the ending time in the top right corner of the player (see PlaybackFragment.updateCornerClocks): switches of
     * the panel itself, beside the time of the controls bar
     */
    private fun appendCornerClocksRows(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_clock),
                { option -> playerData.setGlobalClockEnabled(option.isSelected()) },
                playerData.isGlobalClockEnabled()
            )
        )

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_ending_time),
                { option -> playerData.setGlobalEndingTimeEnabled(option.isSelected()) },
                playerData.isGlobalEndingTimeEnabled()
            )
        )

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_clocks_auto_hide),
                { option -> playerClockData.isAutoHideEnabled = option.isSelected() },
                playerClockData.isAutoHideEnabled
            )
        )

        // The button's switch of Button options: auto-hide on or off for the video playing
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_clocks_button),
                { option ->
                    if (option.isSelected()) {
                        playerTweaksData.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
                    } else {
                        playerTweaksData.setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
                    }
                },
                playerTweaksData.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
            )
        )
    }

    private fun appendPixelRatioCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val pairs = mutableListOf<Pair<String, Float>>()
        pairs.add(Pair("1:1 (16:9 display)", 1.0f))
        pairs.add(Pair("1.11111:1 (16:10 display)", 1.11111f))
        pairs.add(Pair("1.3333:1 (4:3 display)", 1.3333f))
        // There is no display with exact 21:9 proportion???
        // pairs.add(new Pair<>("0.7619:1 (21:9 display)", 0.7619f));
        pairs.add(Pair("0.75:1 (64:27 display)", 0.75f))
        pairs.add(Pair("0.7442:1 (43:18 display)", 0.7442f))
        pairs.add(Pair("0.7407:1 (12:5 display)", 0.7407f))

        for (pair in pairs) {
            options.add(
                UiOptionItem.from(
                    pair.first,
                    { playerTweaksData.setPixelRatio(pair.second) },
                    Helpers.floatEquals(playerTweaksData.getPixelRatio(), pair.second)
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_pixel_ratio), options)
    }

    private fun appendPlaybackModeCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createPlaybackModeCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    /**
     * Only with the user's own Data API key (see VideoCategoryManager), the option keeps its state without one
     */
    private fun appendMusicAutoplayCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val musicAutoplay: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.music_autoplay_enable),
            context!!.getString(R.string.music_autoplay_description),
            { option -> musicAutoplayData.isEnabled = option.isSelected() },
            musicAutoplayData.isEnabled
        )
        options.add(musicAutoplay)

        if (!VideoCategoryManager.isAvailable()) {
            musicAutoplay.setEnabled(false)
            val note = UiOptionItem.from(context!!.getString(R.string.music_autoplay_needs_key))
            note.setNote(true)
            options.add(note)
        }

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.music_autoplay), options)
    }

    private fun appendNetworkEngineCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createNetworkEngineCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    /**
     * The clients put in order with the remote (see OptionCategory.reorderList). Read again each time it's opened.
     */
    private fun appendClientOrderCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (client in mediaServiceData.getClientOrder()) {
            options.add(UiOptionItem.from(AppDialogUtil.getClientTitle(context!!, client), null, false, client))
        }

        settingsPresenter.appendReorderCategory(context!!.getString(R.string.client_order), options) { items ->
            val clients = mutableListOf<String>()

            for (item in items!!) {
                clients.add(item.getData() as String)
            }

            mediaServiceData.setClientOrder(clients)
        }
    }

    private fun appendPlayerExitCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.app_double_back_exit, GeneralData.EXIT_DOUBLE_BACK),
            intArrayOf(R.string.app_single_back_exit, GeneralData.EXIT_SINGLE_BACK)
        )) {
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    { generalData.setPlayerExitShortcut(pair[1]) },
                    generalData.playerExitShortcut == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_exit_shortcut), options)
    }

    private fun appendMiscCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.suggestions_horizontally_scrolled),
                { option -> playerTweaksData.setSuggestionsHorizontallyScrolled(option.isSelected()) },
                playerTweaksData.isSuggestionsHorizontallyScrolled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.dont_resize_video_to_fit_dialog),
                { option -> playerTweaksData.setDontResizeVideoToFitDialogEnabled(option.isSelected()) },
                playerTweaksData.isDontResizeVideoToFitDialogEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_section_playlist),
                { option -> playerTweaksData.setSectionPlaylistEnabled(option.isSelected()) },
                playerTweaksData.isSectionPlaylistEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_chapter_notification2),
                { option -> playerTweaksData.setChapterNotificationEnabled(option.isSelected()) },
                playerTweaksData.isChapterNotificationEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.search_background_playback),
                { option -> searchData.isTempBackgroundModeEnabled = option.isSelected() },
                searchData.isTempBackgroundModeEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_loop_shorts),
                { option -> playerTweaksData.setLoopShortsEnabled(option.isSelected()) },
                playerTweaksData.isLoopShortsEnabled()
            )
        )

        // options.add(UiOptionItem.from(getContext().getString(R.string.app_corner_clock),
        //        option -> {
        //            generalData.enableGlobalClock(option.isSelected());
        //            restartApp = true;
        //        },
        //        generalData.isGlobalClockEnabled()));
        //
        // options.add(UiOptionItem.from(getContext().getString(R.string.player_corner_clock),
        //        option -> playerData.enableGlobalClock(option.isSelected()),
        //        playerData.isGlobalClockEnabled()));
        //
        // options.add(UiOptionItem.from(getContext().getString(R.string.player_corner_ending_time),
        //        option -> playerData.enableGlobalEndingTime(option.isSelected()),
        //        playerData.isGlobalEndingTimeEnabled()));

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.remember_position_of_live_videos),
                { option -> playerTweaksData.setRememberPositionOfLiveVideosEnabled(option.isSelected()) },
                playerTweaksData.isRememberPositionOfLiveVideosEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.remember_position_of_short_videos),
                { option -> playerTweaksData.setRememberPositionOfShortVideosEnabled(option.isSelected()) },
                playerTweaksData.isRememberPositionOfShortVideosEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_speed_button_old_behavior),
                { option -> playerTweaksData.setSpeedButtonOldBehaviorEnabled(option.isSelected()) },
                playerTweaksData.isSpeedButtonOldBehaviorEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_global_focus),
                context!!.getString(R.string.player_global_focus_desc),
                { option -> playerTweaksData.setSyncRowButtonIndexEnabled(option.isSelected()) },
                playerTweaksData.isSyncRowButtonIndexEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_ui_animations),
                { option -> playerTweaksData.setUIAnimationsEnabled(option.isSelected()) },
                playerTweaksData.isUIAnimationsEnabled()
            )
        )

        // See: Utils.updateTooltip
        // options.add(UiOptionItem.from(getContext().getString(R.string.player_show_tooltips) + ": " + getContext().getString(R.string.long_press_for_options),
        //        option -> {
        //            generalData.enableFirstUseTooltip(option.isSelected());
        //            restartApp = true;
        //        },
        //        generalData.isFirstUseTooltipEnabled()));

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_button_long_click),
                { option -> playerTweaksData.setButtonLongClickEnabled(option.isSelected()) },
                playerTweaksData.isButtonLongClickEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.queue_respects_playback_mode),
                { option -> playerTweaksData.setQueueRespectsPlaybackMode(option.isSelected()) },
                playerTweaksData.isQueueRespectsPlaybackMode()
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.settings_misc_options), options)
    }

    private fun appendDeveloperCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.force_legacy_codecs),
                context!!.getString(R.string.force_legacy_codecs_desc),
                { option -> playerData.setLegacyCodecsForced(option.isSelected()) },
                playerData.isLegacyCodecsForced
            )
        )

        // On, but suspended on the device after it froze the picture in two runs (see TunnelingFallback): said, and set again, tried again
        // till it freezes once more (see TunnelingFallback#reset, which keeps when)
        val isTunnelingSuspended = playerTweaksData.isTunneledPlaybackEnabled() && TunnelingFallback.isSuspended(context!!)
        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.tunneled_video_playback),
                context!!.getString(
                    if (isTunnelingSuspended) {
                        R.string.tunneled_video_playback_suspended_desc
                    } else {
                        R.string.tunneled_video_playback_desc
                    }
                ),
                { option ->
                    playerTweaksData.setTunneledPlaybackEnabled(option.isSelected())
                    TunnelingFallback.reset(context!!)
                    if (option.isSelected()) {
                        // Tunneled playback works only with SurfaceView
                        playerTweaksData.setTextureViewEnabled(false)
                    }
                },
                playerTweaksData.isTunneledPlaybackEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.skip_codec_profile_check),
                context!!.getString(R.string.skip_codec_profile_check_desc),
                { option -> playerTweaksData.setProfileLevelCheckSkipped(option.isSelected()) },
                playerTweaksData.isProfileLevelCheckSkipped()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.force_sw_codec),
                context!!.getString(R.string.force_sw_codec_desc),
                { option -> playerTweaksData.setSWDecoderForced(option.isSelected()) },
                playerTweaksData.isSWDecoderForced()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.keep_finished_activities),
                { option -> playerTweaksData.setKeepFinishedActivityEnabled(option.isSelected()) },
                playerTweaksData.isKeepFinishedActivityEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.hide_settings_section),
                { option ->
                    sidebarService.enableSettingsSection(!option.isSelected())
                    restartApp = true
                },
                !sidebarService.isSettingsSectionEnabled()
            )
        )

        // Disabled inside RetrofitHelper
        // options.add(UiOptionItem.from("Prefer IPv4 DNS",
        //        option -> GlobalPreferences.instance(getContext()).preferIPv4Dns(option.isSelected()),
        //        GlobalPreferences.instance(getContext()).isIPv4DnsPreferred()));
        //
        // options.add(UiOptionItem.from("Enable DNS over HTTPS",
        //        option -> GlobalPreferences.instance(getContext()).enableDnsOverHttps(option.isSelected()),
        //        GlobalPreferences.instance(getContext()).isDnsOverHttpsEnabled()));

        // Need to be enabled on older version of ExoPlayer (e.g. 2.10.6).
        // It's because there's no tweaks for modern devices.
        // options.add(UiOptionItem.from("Enable set output surface workaround",
        //        option -> playerTweaksData.enableSetOutputSurfaceWorkaround(option.isSelected()),
        //        playerTweaksData.isSetOutputSurfaceWorkaroundEnabled()));

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.player_tweaks), options)
    }
}

private fun panel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
