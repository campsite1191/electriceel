package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.AppDialogUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubtitleSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val playerData: PlayerData
) : BasePresenter<Void>(context) {

    fun show() {
        AppDialogEntryPoint.from(requireNotNull(context)).showPanel(
            requireNotNull(context).getString(R.string.subtitle_category_title),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@SubtitleSettingsPresenter.appendRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSubtitleChannelOption(requireNotNull(context)))
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSentenceSubtitlesOption(requireNotNull(context)))
        // No video's captions here: off in general (see CaptionStylesData)
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createCaptionStylesOption(requireNotNull(context), false))
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createMuteCensoredWordsOption(requireNotNull(context)))
        // Can't work properly. There is no robust language detection.
        // appendSubtitleLanguageCategory(settingsPresenter);
        // appendMoreSubtitlesSwitch(settingsPresenter);
        appendSubtitleStyleCategory(settingsPresenter)
        appendSubtitleSizeCategory(settingsPresenter)
        appendSubtitlePositionCategory(settingsPresenter)
    }

    private fun appendSubtitleStyleCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createSubtitleStylesCategory(requireNotNull(context))
        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendSubtitleSizeCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createSubtitleSizeCategory(requireNotNull(context))
        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendSubtitlePositionCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createSubtitlePositionCategory(requireNotNull(context))
        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendMoreSubtitlesSwitch(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                "Unlock more subtitles",
                { option -> MediaServiceData.instance.updateMoreSubtitlesUnlocked(option.isSelected()) },
                MediaServiceData.instance.isMoreSubtitlesUnlocked()
            )
        )
    }
}
