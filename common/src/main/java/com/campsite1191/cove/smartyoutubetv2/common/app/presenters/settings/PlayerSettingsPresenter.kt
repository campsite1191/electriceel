package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.annotation.SuppressLint
import android.content.Context
import android.util.Pair
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.service.SidebarService
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.TunnelingFallback
import com.campsite1191.cove.smartyoutubetv2.common.misc.VideoCategoryManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.EndScreenData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.InfoCardData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MusicAutoplayData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerButtons
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerClockData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SearchData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData
import java.text.NumberFormat
import java.util.Locale

class PlayerSettingsPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val mPlayerData: PlayerData = PlayerData.instance(context)
    private val mPlayerTweaksData: PlayerTweaksData = PlayerTweaksData.instance(context)
    private val mSearchData: SearchData = SearchData.instance(context)
    private val mGeneralData: GeneralData = GeneralData.instance(context)
    private val mSidebarService: SidebarService = SidebarService.instance(context)
    private val mMediaServiceData: MediaServiceData = MediaServiceData.instance()
    private var mRestartApp = false
    private val mOnFinish = Runnable {
        if (mRestartApp) {
            mRestartApp = false
            MessageHelpers.showLongMessage(context, R.string.msg_restart_app)
        }
    }

    /**
     * The Playback mode card of the Player settings, in General (was in the General panel)
     */
    fun showPlaybackMode() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.action_repeat_mode),
            panel { appendPlaybackModeRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.music_autoplay),
            panel { appendMusicAutoplayRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.player_network_stack),
            panel { appendNetworkEngineRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.client_order),
            panel { appendClientOrderRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.player_ui_hide_behavior),
            panel { appendUIAutoHideRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.player_pixel_ratio),
            panel { appendPixelRatioRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_time_options),
            panel { appendTimeRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_video),
            panel { appendVideoRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_audio),
            panel { appendAudioRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_show_options),
            panel { appendShowsRows(it) },
            mOnFinish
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
                { option -> mPlayerTweaksData.setPlayerUiOnNextEnabled(option.isSelected()) },
                mPlayerTweaksData.isPlayerUiOnNextEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_likes_count),
                { option -> mPlayerTweaksData.setLikesCounterEnabled(option.isSelected()) },
                mPlayerTweaksData.isLikesCounterEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_show_tooltips),
                { option -> mPlayerData.setTooltipsEnabled(option.isSelected()) },
                mPlayerData.isTooltipsEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.real_channel_icon),
                { option -> mPlayerTweaksData.setRealChannelIconEnabled(option.isSelected()) },
                mPlayerTweaksData.isRealChannelIconEnabled()
            )
        )

        val endScreenData: EndScreenData = EndScreenData.instance(context)
        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_end_screen),
                context!!.getString(R.string.player_end_screen_desc),
                { option -> endScreenData.setShowEnabled(option.isSelected()) },
                endScreenData.isShowEnabled()
            )
        )

        val infoCardData: InfoCardData = InfoCardData.instance(context)
        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_info_cards),
                context!!.getString(R.string.player_info_cards_desc),
                { option -> infoCardData.setShowEnabled(option.isSelected()) },
                infoCardData.isShowEnabled()
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.settings_show_options), options)
    }

    /**
     * The Place to the left card of the Player settings, in General: chat and comments on the left (was in Misc)
     */
    fun showPlaces() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_places),
            panel { appendPlacesRows(it) },
            mOnFinish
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
                { option -> mPlayerTweaksData.setChatPlacedLeft(option.isSelected()) },
                mPlayerTweaksData.isChatPlacedLeft()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.place_comments_left),
                { option -> mPlayerTweaksData.setCommentsPlacedLeft(option.isSelected()) },
                mPlayerTweaksData.isCommentsPlacedLeft()
            )
        )

        val title = context!!.getString(R.string.settings_places)
        settingsPresenter.appendToggleCategory(title, options)
    }

    /**
     * The Disable options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showDisables() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_disable_options),
            panel { appendDisablesRows(it) },
            mOnFinish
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
                { option -> mPlayerTweaksData.setSuggestionsDisabled(option.isSelected()) },
                mPlayerTweaksData.isSuggestionsDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.playback_notifications_fix),
                context!!.getString(R.string.playback_notifications_fix_desc),
                { option -> mPlayerTweaksData.setPlaybackNotificationsDisabled(option.isSelected()) },
                mPlayerTweaksData.isPlaybackNotificationsDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_network_error_fixing),
                context!!.getString(R.string.disable_network_error_fixing_desc),
                { option -> mPlayerTweaksData.setNetworkErrorFixingDisabled(option.isSelected()) },
                mPlayerTweaksData.isNetworkErrorFixingDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_stream_buffer),
                context!!.getString(R.string.disable_stream_buffer_desc),
                { option -> mPlayerTweaksData.setBufferOnStreamsDisabled(option.isSelected()) },
                mPlayerTweaksData.isBufferOnStreamsDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_vsync),
                context!!.getString(R.string.disable_vsync_desc),
                { option -> mPlayerTweaksData.setSnappingToVsyncDisabled(option.isSelected()) },
                mPlayerTweaksData.isSnappingToVsyncDisabled()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_disable_options), options)
    }

    /**
     * The Unlock options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showUnlocks() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_unlock_options),
            panel { appendUnlocksRows(it) },
            mOnFinish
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
                { option -> mPlayerTweaksData.setAllFormatsUnlocked(option.isSelected()) },
                mPlayerTweaksData.isAllFormatsUnlocked()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_unlock_options), options)
    }

    /**
     * The Frame options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showFrameDrops() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_frame_options),
            panel { appendFrameDropsRows(it) },
            mOnFinish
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
                { option -> mPlayerTweaksData.setAmlogicFixEnabled(option.isSelected()) },
                mPlayerTweaksData.isAmlogicFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.amazon_frame_drop_fix),
                context!!.getString(R.string.amazon_frame_drop_fix_desc),
                { option -> mPlayerTweaksData.setAmazonFrameDropFixEnabled(option.isSelected()) },
                mPlayerTweaksData.isAmazonFrameDropFixEnabled()
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_frame_options), options)
    }

    /**
     * The Fix options card of the Player settings (was in General: Misc and Developer options)
     */
    fun showFixes() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_fix_options),
            panel { appendFixesRows(it) },
            mOnFinish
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
                    mPlayerTweaksData.setOculusQuestFixEnabled(option.isSelected())
                    mRestartApp = true
                },
                mPlayerTweaksData.isOculusQuestFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.ambilight_ratio_fix),
                context!!.getString(R.string.ambilight_ratio_fix_desc),
                { option ->
                    mPlayerTweaksData.setTextureViewEnabled(option.isSelected())
                    if (option.isSelected()) {
                        // Tunneled playback works only with SurfaceView
                        mPlayerTweaksData.setTunneledPlaybackEnabled(false)
                    }
                },
                mPlayerTweaksData.isTextureViewEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.live_stream_fix),
                context!!.getString(R.string.live_stream_fix_desc),
                { option ->
                    mPlayerTweaksData.setHlsStreamsForced(option.isSelected())
                },
                mPlayerTweaksData.isHlsStreamsForced()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.live_stream_fix_4k),
                context!!.getString(R.string.live_stream_fix_4k_desc),
                { option ->
                    mPlayerTweaksData.setDashUrlStreamsForced(option.isSelected())
                },
                mPlayerTweaksData.isDashUrlStreamsForced()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.fix_empty_subs_and_channels),
                { option -> mMediaServiceData.isLegacyUIEnabled = option.isSelected() },
                mMediaServiceData.isLegacyUIEnabled
            )
        )

        rows.appendToggleCategory(context!!.getString(R.string.settings_fix_options), options)
    }

    /**
     * The Button options card of the Player settings, in General: the player buttons and what OK does (was in General)
     */
    fun showButtons() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_button_options),
            panel { appendButtonsRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_misc_options),
            panel { appendMiscRows(it) },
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
     * The Developer options card of the Player settings, in General (was Developer options in General)
     */
    fun showDeveloper() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.player_tweaks),
            panel { appendDeveloperRows(it) },
            mOnFinish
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
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_seek_options),
            panel { appendSeeksRows(it) },
            mOnFinish
        )
    }

    /**
     * The rows of the panel showSeeks shows (see SettingsPanel)
     */
    fun appendSeeksRows(settingsPresenter: SettingsRows) {
        appendSeekTypeCategory(settingsPresenter)
        appendSeekingPreviewCategory(settingsPresenter)
        AppDialogUtil.appendSeekIntervalDialogItems(context!!, settingsPresenter, mPlayerData, false)

        // A switch right in the list
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_number_key_seek),
                { option -> mPlayerData.setNumberKeySeekEnabled(option.isSelected()) },
                mPlayerData.isNumberKeySeekEnabled()
            )
        )
    }

    private fun appendAudioOptionsCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_audio_focus),
                { option -> mPlayerTweaksData.setAudioFocusEnabled(option.isSelected()) },
                mPlayerTweaksData.isAudioFocusEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_auto_volume),
                { option -> mPlayerTweaksData.setPlayerAutoVolumeEnabled(option.isSelected()) },
                mPlayerTweaksData.isPlayerAutoVolumeEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_time_stretching),
                context!!.getString(R.string.player_time_stretching_desc),
                { option -> mPlayerTweaksData.setAudioTimeStretchingEnabled(option.isSelected()) },
                mPlayerTweaksData.isAudioTimeStretchingEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.audio_sync_fix),
                context!!.getString(R.string.audio_sync_fix_desc),
                { option -> mPlayerTweaksData.setAudioSyncFixEnabled(option.isSelected()) },
                mPlayerTweaksData.isAudioSyncFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.unlock_high_bitrate_audio_formats),
                { option -> mPlayerTweaksData.setUnsafeAudioFormatsEnabled(option.isSelected()) },
                mPlayerTweaksData.isUnsafeAudioFormatsEnabled()
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.settings_audio), options)
    }

    private fun appendOKButtonCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_only_ui),
                { mPlayerData.setOKButtonBehavior(PlayerData.OK_ONLY_UI) },
                mPlayerData.getOKButtonBehavior() == PlayerData.OK_ONLY_UI
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_ui_and_pause),
                { mPlayerData.setOKButtonBehavior(PlayerData.OK_UI_AND_PAUSE) },
                mPlayerData.getOKButtonBehavior() == PlayerData.OK_UI_AND_PAUSE
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_only_pause),
                { mPlayerData.setOKButtonBehavior(PlayerData.OK_ONLY_PAUSE) },
                mPlayerData.getOKButtonBehavior() == PlayerData.OK_ONLY_PAUSE
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_toggle_speed),
                { mPlayerData.setOKButtonBehavior(PlayerData.OK_TOGGLE_SPEED) },
                mPlayerData.getOKButtonBehavior() == PlayerData.OK_TOGGLE_SPEED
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
                { mPlayerData.setUiHideTimeoutSec(PlayerData.AUTO_HIDE_NEVER) },
                mPlayerData.getUiHideTimeoutSec() == PlayerData.AUTO_HIDE_NEVER
            )
        )

        for (i in 1..15) {
            val timeoutSec = i
            options.add(
                UiOptionItem.from(
                    context!!.getString(R.string.ui_hide_timeout_sec, i),
                    { mPlayerData.setUiHideTimeoutSec(timeoutSec) },
                    mPlayerData.getUiHideTimeoutSec() == i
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
        val timeoutMs = mPlayerData.getSeekUiHideTimeoutMs()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.seek_ui_hide_same_as_controls),
                { mPlayerData.setSeekUiHideTimeoutMs(PlayerData.SEEK_UI_HIDE_SAME_AS_CONTROLS) },
                timeoutMs == PlayerData.SEEK_UI_HIDE_SAME_AS_CONTROLS
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.option_never),
                { mPlayerData.setSeekUiHideTimeoutMs(PlayerData.AUTO_HIDE_NEVER) },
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
                    { mPlayerData.setSeekUiHideTimeoutMs(optionMs) },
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
                    { mPlayerData.setSeekPreviewMode(pair[1]) },
                    mPlayerData.getSeekPreviewMode() == pair[1]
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
                    val settingsPresenter2: AppDialogPresenter = AppDialogPresenter.instance(context)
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
                            mPlayerTweaksData.setPlayerButtonEnabled(button)
                        } else {
                            mPlayerTweaksData.setPlayerButtonDisabled(button)
                        }
                    },
                    mPlayerTweaksData.isPlayerButtonEnabled(button)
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
        val dialog: AppDialogPresenter = AppDialogPresenter.instance(context)
        appendPlayerButtonsOrderRows(dialog)
        dialog.showDialog(context!!.getString(R.string.player_buttons_order))
    }

    private fun appendPlayerButtonsOrderRows(dialog: SettingsRows) {
        val player = PlayerButtons.PLAYER_MODERN
        val order: List<Long> = mPlayerTweaksData.getPlayerButtonsOrder(player)

        for (row in PlayerButtons.getRows(player)) {
            val options = mutableListOf<OptionItem>()

            // The ones off keep their places between the others (see PlayerTweaksData.setPlayerButtonsOrder)
            for (button in order) {
                if (row.buttons.contains(button) && mPlayerTweaksData.isPlayerButtonEnabled(button)) {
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

                mPlayerTweaksData.setPlayerButtonsOrder(player, buttons)
            }
        }
    }

    private fun appendSeekTypeCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_seek_regular),
                {
                    mPlayerData.setSeekConfirmPauseEnabled(false)
                    mPlayerData.setSeekConfirmPlayEnabled(false)
                },
                !mPlayerData.isSeekConfirmPauseEnabled() && !mPlayerData.isSeekConfirmPlayEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_seek_confirmation_pause),
                {
                    mPlayerData.setSeekConfirmPauseEnabled(true)
                    mPlayerData.setSeekConfirmPlayEnabled(false)
                },
                mPlayerData.isSeekConfirmPauseEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_seek_confirmation_play),
                {
                    mPlayerData.setSeekConfirmPauseEnabled(false)
                    mPlayerData.setSeekConfirmPlayEnabled(true)
                },
                mPlayerData.isSeekConfirmPlayEnabled()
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
                    mPlayerData.setRemainingTimeEnabled(false)
                    mPlayerData.setEndingTimeEnabled(false)
                },
                !mPlayerData.isRemainingTimeEnabled() && !mPlayerData.isEndingTimeEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_show_remaining_time),
                {
                    mPlayerData.setRemainingTimeEnabled(true)
                    mPlayerData.setEndingTimeEnabled(false)
                },
                mPlayerData.isRemainingTimeEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_show_ending_time),
                {
                    mPlayerData.setEndingTimeEnabled(true)
                    mPlayerData.setRemainingTimeEnabled(false)
                },
                mPlayerData.isEndingTimeEnabled()
            )
        )

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.player_show_ending_time), options)
    }

    /**
     * The clock and the ending time in the top right corner of the player (see PlaybackFragment.updateCornerClocks): switches of
     * the panel itself, beside the time of the controls bar
     */
    private fun appendCornerClocksRows(settingsPresenter: SettingsRows) {
        val clockData: PlayerClockData = PlayerClockData.instance(context!!)

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_clock),
                { option -> mPlayerData.setGlobalClockEnabled(option.isSelected()) },
                mPlayerData.isGlobalClockEnabled()
            )
        )

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_ending_time),
                { option -> mPlayerData.setGlobalEndingTimeEnabled(option.isSelected()) },
                mPlayerData.isGlobalEndingTimeEnabled()
            )
        )

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_clocks_auto_hide),
                { option -> clockData.setAutoHideEnabled(option.isSelected()) },
                clockData.isAutoHideEnabled()
            )
        )

        // The button's switch of Button options: auto-hide on or off for the video playing
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.player_corner_clocks_button),
                { option ->
                    if (option.isSelected()) {
                        mPlayerTweaksData.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
                    } else {
                        mPlayerTweaksData.setPlayerButtonDisabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
                    }
                },
                mPlayerTweaksData.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_CLOCKS)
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
        //pairs.add(new Pair<>("0.7619:1 (21:9 display)", 0.7619f));
        pairs.add(Pair("0.75:1 (64:27 display)", 0.75f))
        pairs.add(Pair("0.7442:1 (43:18 display)", 0.7442f))
        pairs.add(Pair("0.7407:1 (12:5 display)", 0.7407f))

        for (pair in pairs) {
            options.add(
                UiOptionItem.from(
                    pair.first,
                    { mPlayerTweaksData.setPixelRatio(pair.second) },
                    Helpers.floatEquals(mPlayerTweaksData.getPixelRatio(), pair.second)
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
        val musicAutoplayData: MusicAutoplayData = MusicAutoplayData.instance(context!!)
        val options = mutableListOf<OptionItem>()

        val musicAutoplay: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.music_autoplay_enable),
            context!!.getString(R.string.music_autoplay_description),
            { option -> musicAutoplayData.setEnabled(option.isSelected()) },
            musicAutoplayData.isEnabled()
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

        for (client in mMediaServiceData.getClientOrder()) {
            options.add(UiOptionItem.from(AppDialogUtil.getClientTitle(context!!, client), null, false, client))
        }

        settingsPresenter.appendReorderCategory(context!!.getString(R.string.client_order), options) { items ->
            val clients = mutableListOf<String>()

            for (item in items!!) {
                clients.add(item.getData() as String)
            }

            mMediaServiceData.setClientOrder(clients)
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
                    { mGeneralData.setPlayerExitShortcut(pair[1]) },
                    mGeneralData.getPlayerExitShortcut() == pair[1]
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
                { option -> mPlayerTweaksData.setSuggestionsHorizontallyScrolled(option.isSelected()) },
                mPlayerTweaksData.isSuggestionsHorizontallyScrolled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.dont_resize_video_to_fit_dialog),
                { option -> mPlayerTweaksData.setDontResizeVideoToFitDialogEnabled(option.isSelected()) },
                mPlayerTweaksData.isDontResizeVideoToFitDialogEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_section_playlist),
                { option -> mPlayerTweaksData.setSectionPlaylistEnabled(option.isSelected()) },
                mPlayerTweaksData.isSectionPlaylistEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_chapter_notification2),
                { option -> mPlayerTweaksData.setChapterNotificationEnabled(option.isSelected()) },
                mPlayerTweaksData.isChapterNotificationEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.search_background_playback),
                { option -> mSearchData.setTempBackgroundModeEnabled(option.isSelected()) },
                mSearchData.isTempBackgroundModeEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_loop_shorts),
                { option -> mPlayerTweaksData.setLoopShortsEnabled(option.isSelected()) },
                mPlayerTweaksData.isLoopShortsEnabled()
            )
        )

        //options.add(UiOptionItem.from(getContext().getString(R.string.app_corner_clock),
        //        option -> {
        //            mGeneralData.enableGlobalClock(option.isSelected());
        //            mRestartApp = true;
        //        },
        //        mGeneralData.isGlobalClockEnabled()));
        //
        //options.add(UiOptionItem.from(getContext().getString(R.string.player_corner_clock),
        //        option -> mPlayerData.enableGlobalClock(option.isSelected()),
        //        mPlayerData.isGlobalClockEnabled()));
        //
        //options.add(UiOptionItem.from(getContext().getString(R.string.player_corner_ending_time),
        //        option -> mPlayerData.enableGlobalEndingTime(option.isSelected()),
        //        mPlayerData.isGlobalEndingTimeEnabled()));

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.remember_position_of_live_videos),
                { option -> mPlayerTweaksData.setRememberPositionOfLiveVideosEnabled(option.isSelected()) },
                mPlayerTweaksData.isRememberPositionOfLiveVideosEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.remember_position_of_short_videos),
                { option -> mPlayerTweaksData.setRememberPositionOfShortVideosEnabled(option.isSelected()) },
                mPlayerTweaksData.isRememberPositionOfShortVideosEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_speed_button_old_behavior),
                { option -> mPlayerTweaksData.setSpeedButtonOldBehaviorEnabled(option.isSelected()) },
                mPlayerTweaksData.isSpeedButtonOldBehaviorEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_global_focus),
                context!!.getString(R.string.player_global_focus_desc),
                { option -> mPlayerTweaksData.setSyncRowButtonIndexEnabled(option.isSelected()) },
                mPlayerTweaksData.isSyncRowButtonIndexEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_ui_animations),
                { option -> mPlayerTweaksData.setUIAnimationsEnabled(option.isSelected()) },
                mPlayerTweaksData.isUIAnimationsEnabled()
            )
        )

        // See: Utils.updateTooltip
        //options.add(UiOptionItem.from(getContext().getString(R.string.player_show_tooltips) + ": " + getContext().getString(R.string.long_press_for_options),
        //        option -> {
        //            mGeneralData.enableFirstUseTooltip(option.isSelected());
        //            mRestartApp = true;
        //        },
        //        mGeneralData.isFirstUseTooltipEnabled()));

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.player_button_long_click),
                { option -> mPlayerTweaksData.setButtonLongClickEnabled(option.isSelected()) },
                mPlayerTweaksData.isButtonLongClickEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.queue_respects_playback_mode),
                { option -> mPlayerTweaksData.setQueueRespectsPlaybackMode(option.isSelected()) },
                mPlayerTweaksData.isQueueRespectsPlaybackMode()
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
                { option -> mPlayerData.setLegacyCodecsForced(option.isSelected()) },
                mPlayerData.isLegacyCodecsForced()
            )
        )

        // On, but suspended on the device after it froze the picture in two runs (see TunnelingFallback): said, and set again, tried again
        // till it freezes once more (see TunnelingFallback#reset, which keeps when)
        val isTunnelingSuspended = mPlayerTweaksData.isTunneledPlaybackEnabled() && TunnelingFallback.isSuspended(context!!)
        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.tunneled_video_playback),
                context!!.getString(
                    if (isTunnelingSuspended) R.string.tunneled_video_playback_suspended_desc
                    else R.string.tunneled_video_playback_desc
                ),
                { option ->
                    mPlayerTweaksData.setTunneledPlaybackEnabled(option.isSelected())
                    TunnelingFallback.reset(context!!)
                    if (option.isSelected()) {
                        // Tunneled playback works only with SurfaceView
                        mPlayerTweaksData.setTextureViewEnabled(false)
                    }
                },
                mPlayerTweaksData.isTunneledPlaybackEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.skip_codec_profile_check),
                context!!.getString(R.string.skip_codec_profile_check_desc),
                { option -> mPlayerTweaksData.setProfileLevelCheckSkipped(option.isSelected()) },
                mPlayerTweaksData.isProfileLevelCheckSkipped()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.force_sw_codec),
                context!!.getString(R.string.force_sw_codec_desc),
                { option -> mPlayerTweaksData.setSWDecoderForced(option.isSelected()) },
                mPlayerTweaksData.isSWDecoderForced()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.keep_finished_activities),
                { option -> mPlayerTweaksData.setKeepFinishedActivityEnabled(option.isSelected()) },
                mPlayerTweaksData.isKeepFinishedActivityEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.hide_settings_section),
                { option ->
                    mSidebarService.enableSettingsSection(!option.isSelected())
                    mRestartApp = true
                },
                !mSidebarService.isSettingsSectionEnabled()
            )
        )

        // Disabled inside RetrofitHelper
        //options.add(UiOptionItem.from("Prefer IPv4 DNS",
        //        option -> GlobalPreferences.instance(getContext()).preferIPv4Dns(option.isSelected()),
        //        GlobalPreferences.instance(getContext()).isIPv4DnsPreferred()));
        //
        //options.add(UiOptionItem.from("Enable DNS over HTTPS",
        //        option -> GlobalPreferences.instance(getContext()).enableDnsOverHttps(option.isSelected()),
        //        GlobalPreferences.instance(getContext()).isDnsOverHttpsEnabled()));

        // Need to be enabled on older version of ExoPlayer (e.g. 2.10.6).
        // It's because there's no tweaks for modern devices.
        //options.add(UiOptionItem.from("Enable set output surface workaround",
        //        option -> mPlayerTweaksData.enableSetOutputSurfaceWorkaround(option.isSelected()),
        //        mPlayerTweaksData.isSetOutputSurfaceWorkaroundEnabled()));

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.player_tweaks), options)
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): PlayerSettingsPresenter = PlayerSettingsPresenter(context)
    }
}

private fun panel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
