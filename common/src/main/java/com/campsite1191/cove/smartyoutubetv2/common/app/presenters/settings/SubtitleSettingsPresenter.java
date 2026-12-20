package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings;

import android.content.Context;
import com.campsite1191.cove.smartyoutubetv2.common.R;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData;
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil;
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData;

public class SubtitleSettingsPresenter extends BasePresenter<Void> {
    private final PlayerData mPlayerData;

    public SubtitleSettingsPresenter(Context context) {
        super(context);
        mPlayerData = PlayerData.instance(context);
    }

    public static SubtitleSettingsPresenter instance(Context context) {
        return new SubtitleSettingsPresenter(context);
    }

    public void show() {
        AppDialogPresenter.instance(getContext()).showPanel(getContext().getString(R.string.subtitle_category_title),
                this::appendRows, null);
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    public void appendRows(SettingsRows settingsPresenter) {
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSubtitleChannelOption(getContext()));
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSentenceSubtitlesOption(getContext()));
        // No video's captions here: off in general (see CaptionStylesData)
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createCaptionStylesOption(getContext(), false));
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createMuteCensoredWordsOption(getContext()));
        // Can't work properly. There is no robust language detection.
        //appendSubtitleLanguageCategory(settingsPresenter);
        //appendMoreSubtitlesSwitch(settingsPresenter);
        appendSubtitleStyleCategory(settingsPresenter);
        appendSubtitleSizeCategory(settingsPresenter);
        appendSubtitlePositionCategory(settingsPresenter);
    }


    private void appendSubtitleStyleCategory(SettingsRows settingsPresenter) {
        OptionCategory category = AppDialogUtil.createSubtitleStylesCategory(getContext());
        settingsPresenter.appendRadioCategory(category.title, category.options);
    }

    private void appendSubtitleSizeCategory(SettingsRows settingsPresenter) {
        OptionCategory category = AppDialogUtil.createSubtitleSizeCategory(getContext());
        settingsPresenter.appendRadioCategory(category.title, category.options);
    }

    private void appendSubtitlePositionCategory(SettingsRows settingsPresenter) {
        OptionCategory category = AppDialogUtil.createSubtitlePositionCategory(getContext());
        settingsPresenter.appendRadioCategory(category.title, category.options);
    }

    private void appendMoreSubtitlesSwitch(SettingsRows settingsPresenter) {
        settingsPresenter.appendSingleSwitch(UiOptionItem.from("Unlock more subtitles",
                option -> MediaServiceData.instance().setMoreSubtitlesUnlocked(option.isSelected()),
                MediaServiceData.instance().isMoreSubtitlesUnlocked()));
    }
}
