package com.liskovsoft.smartyoutubetv2.common.app.presenters.settings;

import android.annotation.SuppressLint;
import android.content.Context;

import androidx.annotation.VisibleForTesting;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsRows;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.KeyTesterPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.NetworkData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.prefs.SearchData;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.common.utils.PasswordDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.youtubeapi.service.internal.MediaServiceData;

import java.util.ArrayList;
import java.util.List;

public class GeneralSettingsPresenter extends BasePresenter<Void> {
    private final GeneralData mGeneralData;
    private final PlayerData mPlayerData;
    private final PlayerTweaksData mPlayerTweaksData;
    private final MainUIData mMainUIData;
    private final MediaServiceData mMediaServiceData;
    private final NetworkData mNetworkData;
    private boolean mRestartApp;
    private final Runnable mOnFinish = () -> {
        if (mRestartApp) {
            mRestartApp = false;
            MessageHelpers.showLongMessage(getContext(), R.string.msg_restart_app);
        }
    };

    private GeneralSettingsPresenter(Context context) {
        super(context);
        mGeneralData = GeneralData.instance(context);
        mPlayerData = PlayerData.instance(context);
        mPlayerTweaksData = PlayerTweaksData.instance(context);
        mMainUIData = MainUIData.instance(context);
        mMediaServiceData = MediaServiceData.instance();
        mNetworkData = NetworkData.instance(context);
    }

    public static GeneralSettingsPresenter instance(Context context) {
        return new GeneralSettingsPresenter(context);
    }

    /**
     * The Background playback card of the System settings, in General (was in the General panel)
     */
    public void showBackgroundPlayback() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.category_background_playback),
                this::appendBackgroundPlaybackRows, mOnFinish);
    }

    /**
     * The rows of the panel showBackgroundPlayback shows (see SettingsPanel)
     */
    public void appendBackgroundPlaybackRows(SettingsRows settingsPresenter) {
        appendBackgroundPlaybackCategory(settingsPresenter);
    }

    /**
     * The Screen dimming card of the System settings, in General (was in the General panel)
     */
    public void showScreenDimming() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.screen_dimming),
                this::appendScreenDimmingRows, mOnFinish);
    }

    /**
     * The rows of the panel showScreenDimming shows (see SettingsPanel)
     */
    public void appendScreenDimmingRows(SettingsRows settingsPresenter) {
        appendScreenDimmingAmountCategory(settingsPresenter);
        appendScreenDimmingTimeoutCategory(settingsPresenter);
    }

    /**
     * The Key remapping card of the System settings, in General (was in the General panel)
     */
    public void showKeyRemapping() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.key_remapping),
                this::appendKeyRemappingRows, mOnFinish);
    }

    /**
     * The rows of the panel showKeyRemapping shows (see SettingsPanel)
     */
    public void appendKeyRemappingRows(SettingsRows settingsPresenter) {
        // What a key is and what the remapping does with it, before the remapping itself
        KeyTesterPresenter.appendRows(getContext(), settingsPresenter);
        appendKeyRemappingCategory(settingsPresenter);
    }

    /**
     * The Network settings card of the System settings, in General (was in the General panel)
     */
    public void showNetwork() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.network_settings),
                this::appendNetworkRows, mOnFinish);
    }

    /**
     * The rows of the panel showNetwork shows (see SettingsPanel)
     */
    public void appendNetworkRows(SettingsRows settingsPresenter) {
        appendInternetCensorship(settingsPresenter);
    }

    /**
     * The History card of the System settings, in General (was in the General panel)
     */
    public void showHistory() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.header_history),
                this::appendHistoryRows, mOnFinish);
    }

    /**
     * The rows of the panel showHistory shows (see SettingsPanel)
     */
    public void appendHistoryRows(SettingsRows settingsPresenter) {
        appendHistoryCategory(settingsPresenter);
    }

    /**
     * The API keys card of the System settings, in General (was in the General panel)
     */
    public void showApiKeys() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.api_keys),
                this::appendApiKeysRows, mOnFinish);
    }

    /**
     * The rows of the panel showApiKeys shows (see SettingsPanel)
     */
    public void appendApiKeysRows(SettingsRows settingsPresenter) {
        appendDataApiKeySwitch(settingsPresenter);
        appendDataApiKeyButton(settingsPresenter);
    }

    /**
     * The Misc options card of the System settings, in General (was Misc in the General panel)
     */
    public void showMisc() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.settings_misc_options),
                this::appendMiscRows, mOnFinish);
    }

    /**
     * The rows of the panel showMisc shows (see SettingsPanel)
     */
    public void appendMiscRows(SettingsRows settingsPresenter) {
        appendMiscCategory(settingsPresenter);
    }

    /**
     * The Child mode card of the System settings, in General (was in Misc options)
     */
    public void showChildMode() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.child_mode),
                this::appendChildModeRows, mOnFinish);
    }

    /**
     * The rows of the panel showChildMode shows (see SettingsPanel)
     */
    public void appendChildModeRows(SettingsRows settingsPresenter) {
        appendChildModeCategory(settingsPresenter);
    }

    /**
     * The Remember options card of the System settings, in General (was in the General panel)
     */
    public void showRemember() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.settings_remember_options),
                this::appendRememberRows, mOnFinish);
    }

    /**
     * The rows of the panel showRemember shows (see SettingsPanel)
     */
    public void appendRememberRows(SettingsRows rows) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from(getContext().getString(R.string.remember_position_subscriptions),
                option -> mGeneralData.setRememberSubscriptionsPositionEnabled(option.isSelected()),
                mGeneralData.isRememberSubscriptionsPositionEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.remember_position_pinned),
                option -> mGeneralData.setRememberPinnedPositionEnabled(option.isSelected()),
                mGeneralData.isRememberPinnedPositionEnabled()));

        rows.appendToggleCategory(getContext().getString(R.string.settings_remember_options), options);
    }

    /**
     * The Disable options card of the System settings, in General (was in the General panel)
     */
    public void showDisable() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.settings_disable_options),
                this::appendDisableRows, mOnFinish);
    }

    /**
     * The rows of the panel showDisable shows (see SettingsPanel)
     */
    public void appendDisableRows(SettingsRows rows) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from(getContext().getString(R.string.disable_screensaver),
                option -> mGeneralData.setScreensaverDisabled(option.isSelected()),
                mGeneralData.isScreensaverDisabled()));

        // Disable long press on buggy controllers.
        options.add(UiOptionItem.from(getContext().getString(R.string.disable_ok_long_press),
                getContext().getString(R.string.disable_ok_long_press_desc),
                option -> mGeneralData.setOkButtonLongPressDisabled(option.isSelected()),
                mGeneralData.isOkButtonLongPressDisabled()));

        rows.appendToggleCategory(getContext().getString(R.string.settings_disable_options), options);
    }

    /**
     * The Password options card of the System settings, in General (was in the General panel)
     */
    public void showPasswords() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.settings_password_options),
                this::appendPasswordsRows, mOnFinish);
    }

    /**
     * The rows of the panel showPasswords shows (see SettingsPanel)
     */
    public void appendPasswordsRows(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from(getContext().getString(R.string.protect_settings_with_password),
                option -> {
                    if (option.isSelected()) {
                        showPasswordDialog(AppDialogPresenter.instance(getContext()), null);
                    } else {
                        mGeneralData.setSettingsPassword(null);
                    }
                },
                mGeneralData.getSettingsPassword() != null));

        options.add(UiOptionItem.from(getContext().getString(R.string.enable_master_password),
                option -> {
                    if (option.isSelected()) {
                        showMasterPasswordDialog(AppDialogPresenter.instance(getContext()), null);
                    } else {
                        mGeneralData.setMasterPassword(null);
                    }
                },
                mGeneralData.getMasterPassword() != null));

        String title = getContext().getString(R.string.settings_password_options);
        settingsPresenter.appendToggleCategory(title, options);
    }

    /**
     * The Exit from options card of the System settings, in General (was in the General panel): one list, the app exit opens from it
     */
    public void showExit() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.settings_exit_options),
                this::appendExitRows, mOnFinish);
    }

    /**
     * The rows of the panel showExit shows (see SettingsPanel)
     */
    public void appendExitRows(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        OptionItem appExit = UiOptionItem.from(getContext().getString(R.string.app_exit_shortcut), option -> showAppExitMenu());
        // Opens a list: its rows are found by the settings search (see setPanel)
        appExit.setMenu(true);
        appExit.setPanel(this::appendAppExitCategory);
        options.add(appExit);

        options.add(UiOptionItem.from( getContext().getString(R.string.player_exit_shortcut) + ": " + getContext().getString(R.string.app_double_back_exit),
                option -> mGeneralData.setPlayerExitShortcut(option.isSelected() ? GeneralData.EXIT_DOUBLE_BACK : GeneralData.EXIT_SINGLE_BACK),
                mGeneralData.getPlayerExitShortcut() == GeneralData.EXIT_DOUBLE_BACK));

        options.add(UiOptionItem.from(getContext().getString(R.string.search_exit_shortcut) + ": " + getContext().getString(R.string.app_double_back_exit),
                option -> mGeneralData.setSearchExitShortcut(option.isSelected() ? GeneralData.EXIT_DOUBLE_BACK : GeneralData.EXIT_SINGLE_BACK),
                mGeneralData.getSearchExitShortcut() == GeneralData.EXIT_DOUBLE_BACK));

        String title = getContext().getString(R.string.settings_exit_options);
        settingsPresenter.appendToggleCategory(title, options);
    }

    private void showAppExitMenu() {
        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        appendAppExitCategory(settingsPresenter);

        settingsPresenter.showDialog(getContext().getString(R.string.app_exit_shortcut));
    }

    private void appendAppExitCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        for (int[] pair : new int[][] {
                {R.string.app_exit_none, GeneralData.EXIT_NONE},
                {R.string.app_double_back_exit, GeneralData.EXIT_DOUBLE_BACK},
                {R.string.app_single_back_exit, GeneralData.EXIT_SINGLE_BACK}}) {
            options.add(UiOptionItem.from(getContext().getString(pair[0]),
                    optionItem -> mGeneralData.setAppExitShortcut(pair[1]),
                    mGeneralData.getAppExitShortcut() == pair[1]));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.app_exit_shortcut), options);
    }

    private void appendBackgroundPlaybackCategory(SettingsRows settingsPresenter) {
        OptionCategory category = AppDialogUtil.createBackgroundPlaybackCategory(getContext(), mPlayerData, mGeneralData);
        settingsPresenter.appendRadioCategory(category.title, category.options);
    }

    private void appendKeyRemappingCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from("OK -> " + getContext().getString(R.string.player_toggle_speed),
                option -> mPlayerData.setOKButtonBehavior(option.isSelected() ? PlayerData.OK_TOGGLE_SPEED : PlayerData.OK_ONLY_UI),
                mPlayerData.getOKButtonBehavior() == PlayerData.OK_TOGGLE_SPEED));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_quick_shorts_skip_alt),
                option -> {
                    mPlayerTweaksData.setQuickSkipShortsAltEnabled(option.isSelected());
                    mGeneralData.setDpadUpDownAction(GeneralData.ACTION_UNDEFINED);
                },
                mPlayerTweaksData.isQuickSkipShortsAltEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_quick_shorts_skip),
                option -> {
                    mPlayerTweaksData.setQuickSkipShortsEnabled(option.isSelected());
                    mGeneralData.resetDpadLeftRightSettings();
                },
                mPlayerTweaksData.isQuickSkipShortsEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_quick_skip_videos_alt),
                option -> {
                    mPlayerTweaksData.setQuickSkipVideosAltEnabled(option.isSelected());
                    mGeneralData.setDpadUpDownAction(GeneralData.ACTION_UNDEFINED);
                },
                mPlayerTweaksData.isQuickSkipVideosAltEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_quick_skip_chapters),
                option -> {
                    mPlayerTweaksData.setQuickSkipChaptersEnabled(option.isSelected());
                    // Unchecked: up/down may be set to volume or speed since (the list doesn't uncheck this one)
                    if (option.isSelected()) {
                        mGeneralData.setDpadUpDownAction(GeneralData.ACTION_UNDEFINED);
                    }
                },
                mPlayerTweaksData.isQuickSkipChaptersEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_quick_skip_videos),
                option -> {
                    mPlayerTweaksData.setQuickSkipVideosEnabled(option.isSelected());
                    mGeneralData.resetDpadLeftRightSettings();
                },
                mPlayerTweaksData.isQuickSkipVideosEnabled()));

        options.add(UiOptionItem.from("Play/Pause -> OK",
                option -> mGeneralData.setRemapPlayToOKEnabled(option.isSelected()),
                mGeneralData.isRemapPlayToOKEnabled()));

        options.add(UiOptionItem.from("DPAD RIGHT/LEFT -> Volume Up/Down",
                option -> {
                    mGeneralData.setRemapDpadLeftToVolumeEnabled(option.isSelected());
                    mPlayerTweaksData.resetDpadLeftRightSettings();
                },
                mGeneralData.isRemapDpadLeftToVolumeEnabled()));

        options.add(UiOptionItem.from("DPAD UP/DOWN -> Volume Up/Down",
                option -> {
                    mGeneralData.setDpadUpDownAction(option.isSelected() ? GeneralData.ACTION_VOLUME_UP_DOWN : GeneralData.ACTION_UNDEFINED);
                    if (option.isSelected()) {
                        mPlayerTweaksData.resetDpadUpDownSettings();
                    }
                },
                mGeneralData.getDpadUpDownAction() == GeneralData.ACTION_VOLUME_UP_DOWN));

        options.add(UiOptionItem.from("DPAD UP/DOWN -> Speed Up/Down",
                option -> {
                    mGeneralData.setDpadUpDownAction(option.isSelected() ? GeneralData.ACTION_SPEED_UP_DOWN : GeneralData.ACTION_UNDEFINED);
                    if (option.isSelected()) {
                        mPlayerTweaksData.resetDpadUpDownSettings();
                    }
                },
                mGeneralData.getDpadUpDownAction() == GeneralData.ACTION_SPEED_UP_DOWN));

        options.add(UiOptionItem.from("Numbers 3/1 -> Speed Up/Down",
                option -> mGeneralData.setRemapNumbersToSpeedEnabled(option.isSelected()),
                mGeneralData.isRemapNumbersToSpeedEnabled()));

        options.add(UiOptionItem.from("Next/Previous -> Fast Forward/Rewind",
                option -> mGeneralData.setNextPreviousAction(option.isSelected() ? GeneralData.ACTION_FAST_FORWARD_REWIND : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getNextPreviousAction() == GeneralData.ACTION_FAST_FORWARD_REWIND));

        options.add(UiOptionItem.from("Next/Previous -> Speed Up/Down",
                option -> mGeneralData.setNextPreviousAction(option.isSelected() ? GeneralData.ACTION_SPEED_UP_DOWN : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getNextPreviousAction() == GeneralData.ACTION_SPEED_UP_DOWN));

        options.add(UiOptionItem.from("Fast Forward/Rewind -> Next/Previous",
                option -> mGeneralData.setFastForwardRewindAction(option.isSelected() ? GeneralData.ACTION_NEXT_PREVIOUS : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getFastForwardRewindAction() == GeneralData.ACTION_NEXT_PREVIOUS));

        options.add(UiOptionItem.from("Fast Forward/Rewind -> Speed Up/Down",
                option -> mGeneralData.setFastForwardRewindAction(option.isSelected() ? GeneralData.ACTION_SPEED_UP_DOWN : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getFastForwardRewindAction() == GeneralData.ACTION_SPEED_UP_DOWN));

        options.add(UiOptionItem.from("Fast Forward/Rewind -> Speed Toggle",
                option -> mGeneralData.setFastForwardRewindAction(option.isSelected() ? GeneralData.ACTION_SPEED_TOGGLE : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getFastForwardRewindAction() == GeneralData.ACTION_SPEED_TOGGLE));

        options.add(UiOptionItem.from("S -> Speed Toggle",
                option -> mGeneralData.setRemapSToSpeedToggleEnabled(option.isSelected()),
                mGeneralData.isRemapSToSpeedToggleEnabled()));

        options.add(UiOptionItem.from("Page Up/Down -> Next/Previous",
                option -> mGeneralData.setPageUpDownAction(option.isSelected() ? GeneralData.ACTION_NEXT_PREVIOUS : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getPageUpDownAction() == GeneralData.ACTION_NEXT_PREVIOUS));

        options.add(UiOptionItem.from("Page Up/Down -> Like/Dislike",
                option -> mGeneralData.setPageUpDownAction(option.isSelected() ? GeneralData.ACTION_LIKE_DISLIKE : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getPageUpDownAction() == GeneralData.ACTION_LIKE_DISLIKE));

        options.add(UiOptionItem.from("Page Up/Down -> Speed Up/Down",
                option -> mGeneralData.setPageUpDownAction(option.isSelected() ? GeneralData.ACTION_SPEED_UP_DOWN : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getPageUpDownAction() == GeneralData.ACTION_SPEED_UP_DOWN));
        
        options.add(UiOptionItem.from("Page Up/Down -> Speed Down/Up",
                option -> mGeneralData.setPageUpDownAction(option.isSelected() ? GeneralData.ACTION_SPEED_DOWN_UP : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getPageUpDownAction() == GeneralData.ACTION_SPEED_DOWN_UP));

        options.add(UiOptionItem.from("Channel Up/Down -> Volume Up/Down",
                option -> mGeneralData.setChannelUpDownAction(option.isSelected() ? GeneralData.ACTION_VOLUME_UP_DOWN : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getChannelUpDownAction() == GeneralData.ACTION_VOLUME_UP_DOWN));

        options.add(UiOptionItem.from("Channel Up/Down -> Next/Previous",
                option -> mGeneralData.setChannelUpDownAction(option.isSelected() ? GeneralData.ACTION_NEXT_PREVIOUS : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getChannelUpDownAction() == GeneralData.ACTION_NEXT_PREVIOUS));

        options.add(UiOptionItem.from("Channel Up/Down -> Like/Dislike",
                option -> mGeneralData.setChannelUpDownAction(option.isSelected() ? GeneralData.ACTION_LIKE_DISLIKE : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getChannelUpDownAction() == GeneralData.ACTION_LIKE_DISLIKE));

        options.add(UiOptionItem.from("Channel Up/Down -> Speed Up/Down",
                option -> mGeneralData.setChannelUpDownAction(option.isSelected() ? GeneralData.ACTION_SPEED_UP_DOWN : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getChannelUpDownAction() == GeneralData.ACTION_SPEED_UP_DOWN));

        options.add(UiOptionItem.from("Channel Up/Down -> Speed Toggle",
                option -> mGeneralData.setChannelUpDownAction(option.isSelected() ? GeneralData.ACTION_SPEED_TOGGLE : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getChannelUpDownAction() == GeneralData.ACTION_SPEED_TOGGLE));

        options.add(UiOptionItem.from("Channel Up/Down -> Search",
                option -> mGeneralData.setChannelUpDownAction(option.isSelected() ? GeneralData.ACTION_SEARCH : GeneralData.ACTION_UNDEFINED),
                mGeneralData.getChannelUpDownAction() == GeneralData.ACTION_SEARCH));

        settingsPresenter.appendToggleCategory(getContext().getString(R.string.key_remapping), options);
    }

    private void appendScreenDimmingAmountCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        int activeMode = mGeneralData.getScreensaverDimmingPercents();

        for (int dimPercents : Helpers.range(10, 80, 10)) {
            options.add(UiOptionItem.from(
                    dimPercents + "%",
                    option -> mGeneralData.setScreensaverDimmingPercents(dimPercents),
                    activeMode == dimPercents));
        }

        for (int dimPercents : Helpers.range(85, 100, 5)) {
            options.add(UiOptionItem.from(
                    dimPercents + "%",
                    option -> mGeneralData.setScreensaverDimmingPercents(dimPercents),
                    activeMode == dimPercents));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.screen_dimming_amount), options);
    }

    @SuppressLint("StringFormatMatches")
    private void appendScreenDimmingTimeoutCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        int screensaverTimeoutMs = mGeneralData.getScreensaverTimeoutMs();

        options.add(UiOptionItem.from(
                getContext().getString(R.string.option_never),
                option -> mGeneralData.setScreensaverTimeoutMs(GeneralData.SCREENSAVER_TIMEOUT_NEVER),
                screensaverTimeoutMs == GeneralData.SCREENSAVER_TIMEOUT_NEVER));

        for (int timeoutSec : new int[] {5, 15, 30}) {
            int timeoutMs = timeoutSec * 1_000;
            options.add(UiOptionItem.from(
                    getContext().getString(R.string.ui_hide_timeout_sec, timeoutSec),
                    option -> mGeneralData.setScreensaverTimeoutMs(timeoutMs),
                    screensaverTimeoutMs == timeoutMs));
        }

        for (int i = 1; i <= 15; i++) {
            int timeoutMs = i * 60 * 1_000;
            options.add(UiOptionItem.from(
                    getContext().getString(R.string.screen_dimming_timeout_min, i),
                    option -> mGeneralData.setScreensaverTimeoutMs(timeoutMs),
                    screensaverTimeoutMs == timeoutMs));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.screen_dimming_timeout), options);
    }


    private void appendHistoryCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        for (int[] pair : new int[][] {
                {R.string.auto_history, GeneralData.HISTORY_AUTO},
                {R.string.enable_history, GeneralData.HISTORY_ENABLED},
                {R.string.disable_history_local, GeneralData.HISTORY_DISABLED},
                {R.string.disable_history_global, GeneralData.HISTORY_PAUSED}}) {
            options.add(UiOptionItem.from(getContext().getString(pair[0]),
                    optionItem -> MediaServiceManager.instance().applyHistoryState(getContext(), pair[1]),
                    mGeneralData.getHistoryState() == pair[1]));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.header_history), options);
    }

    private void appendChildModeCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from(getContext().getString(R.string.child_mode),
                getContext().getString(R.string.child_mode_desc),
                option -> {
                    if (option.isSelected()) {
                        AppDialogUtil.showConfirmationDialog(getContext(), getContext().getString(R.string.lost_setting_warning),
                                () -> showPasswordDialog(AppDialogPresenter.instance(getContext()), () -> enableChildMode(option.isSelected())),
                                () -> AppDialogPresenter.instance(getContext()).closeDialog());
                    } else {
                        mGeneralData.setSettingsPassword(null);
                        enableChildMode(option.isSelected());
                        AppDialogPresenter.instance(getContext()).closeDialog();
                    }
                },
                mGeneralData.isChildModeEnabled()));

        settingsPresenter.appendToggleCategory(getContext().getString(R.string.child_mode), options);
    }

    private void appendMiscCategory(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from(getContext().getString(R.string.return_to_launcher),
                option -> mGeneralData.setReturnToLauncherEnabled(option.isSelected()),
                mGeneralData.isReturnToLauncherEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.select_channel_section),
                option -> mGeneralData.setSelectChannelSectionEnabled(option.isSelected()),
                mGeneralData.isSelectChannelSectionEnabled()));

        settingsPresenter.appendToggleCategory(getContext().getString(R.string.settings_misc_options), options);
    }

    private void appendDataApiKeySwitch(SettingsRows settingsPresenter) {
        settingsPresenter.appendSingleSwitch(UiOptionItem.from(getContext().getString(R.string.data_api_key),
                option -> {
                    if (option.isSelected()) {
                        showDataApiKeyDialog(AppDialogPresenter.instance(getContext()));
                    } else {
                        mMediaServiceData.setDataApiKey(null);
                    }
                },
                mMediaServiceData.getDataApiKey() != null));
    }

    /**
     * Opens the key in the editor: the switch can only enter a new key or remove the current one
     */
    private void appendDataApiKeyButton(SettingsRows settingsPresenter) {
        settingsPresenter.appendSingleButton(UiOptionItem.from(getContext().getString(R.string.data_api_key_change),
                option -> showDataApiKeyDialog(AppDialogPresenter.instance(getContext()))));
    }

    private void appendInternetCensorship(SettingsRows settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        appendConscrypt(settingsPresenter, options);

        settingsPresenter.appendToggleCategory(getContext().getString(R.string.network_settings), options);
    }

    private void appendConscrypt(SettingsRows settingsPresenter, List<OptionItem> options) {
        options.add(UiOptionItem.from(getContext().getString(R.string.enable_conscrypt),
                getContext().getString(R.string.enable_conscrypt_desc),
                option -> {
                    mNetworkData.setConscryptEnabled(option.isSelected());
                    mRestartApp = true;
                },
                mNetworkData.isConscryptEnabled()));
    }

    private void enableChildMode(boolean enable) {
        mGeneralData.setChildModeEnabled(enable);

        int playerButtons = PlayerTweaksData.PLAYER_BUTTON_PLAY_PAUSE | PlayerTweaksData.PLAYER_BUTTON_NEXT | PlayerTweaksData.PLAYER_BUTTON_PREVIOUS |
                    PlayerTweaksData.PLAYER_BUTTON_DISLIKE | PlayerTweaksData.PLAYER_BUTTON_LIKE | PlayerTweaksData.PLAYER_BUTTON_SCREEN_DIMMING |
                    PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL | PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE | PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL |
                    PlayerTweaksData.PLAYER_BUTTON_PIP | PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED | PlayerTweaksData.PLAYER_BUTTON_SUBTITLES |
                    PlayerTweaksData.PLAYER_BUTTON_VIDEO_ZOOM | PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST;
        long menuItems = MainUIData.MENU_ITEM_SHOW_QUEUE | MainUIData.MENU_ITEM_ADD_TO_QUEUE | MainUIData.MENU_ITEM_PLAY_NEXT |
                    MainUIData.MENU_ITEM_STREAM_REMINDER | MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST;

        PlayerTweaksData tweaksData = PlayerTweaksData.instance(getContext());
        SearchData searchData = SearchData.instance(getContext());

        // Remove all
        mMainUIData.setTopButtonDisabled(Integer.MAX_VALUE);
        tweaksData.setPlayerButtonDisabled(Long.MAX_VALUE);
        mMainUIData.setAllMenuItemsDisabled();
        BrowsePresenter.instance(getContext()).enableAllSections(false);
        searchData.setPopularSearchesDisabled(true);

        if (enable) {
            // apply child tweaks. No top buttons: no search and no other account (see NavigateTitleView)
            tweaksData.setPlayerButtonEnabled(playerButtons);
            mMainUIData.setMenuItemsEnabled(menuItems);
            mPlayerData.setPlaybackMode(PlayerConstants.PLAYBACK_MODE_LIST);
            BrowsePresenter.instance(getContext()).enableSection(MediaGroup.TYPE_HISTORY, true);
            BrowsePresenter.instance(getContext()).enableSection(MediaGroup.TYPE_USER_PLAYLISTS, true);
            BrowsePresenter.instance(getContext()).enableSection(MediaGroup.TYPE_SUBSCRIPTIONS, true);
            BrowsePresenter.instance(getContext()).enableSection(MediaGroup.TYPE_CHANNEL_UPLOADS, true);
        } else {
            // apply default tweaks
            mMainUIData.setTopButtonEnabled(MainUIData.TOP_BUTTON_DEFAULT);
            tweaksData.setPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_DEFAULT);
            mMainUIData.setDefaultMenuItemsEnabled();
            BrowsePresenter.instance(getContext()).enableAllSections(true);
            // Each one is enabled again at its default index in a shorter list (see SidebarService.enableSection), so they're out of order
            BrowsePresenter.instance(getContext()).sortSectionsByDefault();
            tweaksData.setSuggestionsDisabled(false);
            mPlayerData.setPlaybackMode(PlayerConstants.PLAYBACK_MODE_ALL);
            searchData.setPopularSearchesDisabled(false);
        }
    }

    private void showPasswordDialog(AppDialogPresenter settingsPresenter, Runnable onSuccess) {
        if (mGeneralData.getSettingsPassword() != null) {
            if (onSuccess != null) {
                onSuccess.run();
            }
            return;
        }

        settingsPresenter.closeDialog();
        PasswordDialog.showNew(
                getContext(),
                getContext().getString(R.string.protect_settings_with_password),
                newValue -> {
                    mGeneralData.setSettingsPassword(newValue);
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                    return true;
                });
    }

    private void showDataApiKeyDialog(AppDialogPresenter settingsPresenter) {
        settingsPresenter.closeDialog();
        SimpleEditDialog.show(
                getContext(),
                getContext().getString(R.string.data_api_key),
                getContext().getString(R.string.data_api_key_hint),
                mMediaServiceData.getDataApiKey(),
                newValue -> {
                    mMediaServiceData.setDataApiKey(newValue);
                    checkDataApiKey(mMediaServiceData.getDataApiKey());
                    return true;
                });
    }

    private void checkDataApiKey(String key) {
        if (key == null) {
            return;
        }

        Context context = getContext();

        RxHelper.execute(getMediaItemService().checkDataApiKeyObserve(key),
                reason -> MessageHelpers.showLongMessage(context, reason.isEmpty() ?
                        context.getString(R.string.data_api_key_works) : context.getString(R.string.data_api_key_fails, reason)),
                error -> MessageHelpers.showLongMessage(context, context.getString(R.string.data_api_key_fails, error.getMessage())));
    }

    private void showMasterPasswordDialog(AppDialogPresenter settingsPresenter, Runnable onSuccess) {
        if (mGeneralData.getMasterPassword() != null) {
            if (onSuccess != null) {
                onSuccess.run();
            }
            return;
        }

        settingsPresenter.closeDialog();
        PasswordDialog.showNew(
                getContext(),
                getContext().getString(R.string.enable_master_password),
                newValue -> {
                    mGeneralData.setMasterPassword(newValue);
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                    return true;
                });
    }
}
