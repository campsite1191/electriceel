package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData

class SubtitleSettingsPresenter(context: Context) : BasePresenter<Void>(context) {
    private val mPlayerData: PlayerData = PlayerData.instance(context!!)

    fun show() {
        AppDialogPresenter.instance(context!!).showPanel(
            context!!.getString(R.string.subtitle_category_title),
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
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSubtitleChannelOption(context!!))
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createSentenceSubtitlesOption(context!!))
        // No video's captions here: off in general (see CaptionStylesData)
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createCaptionStylesOption(context!!, false))
        settingsPresenter.appendSingleSwitch(AppDialogUtil.createMuteCensoredWordsOption(context!!))
        // Can't work properly. There is no robust language detection.
        //appendSubtitleLanguageCategory(settingsPresenter);
        //appendMoreSubtitlesSwitch(settingsPresenter);
        appendSubtitleStyleCategory(settingsPresenter)
        appendSubtitleSizeCategory(settingsPresenter)
        appendSubtitlePositionCategory(settingsPresenter)
    }

    private fun appendSubtitleStyleCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createSubtitleStylesCategory(context!!)
        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendSubtitleSizeCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createSubtitleSizeCategory(context!!)
        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendSubtitlePositionCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createSubtitlePositionCategory(context!!)
        settingsPresenter.appendRadioCategory(category.title, category.options)
    }

    private fun appendMoreSubtitlesSwitch(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                "Unlock more subtitles",
                { option -> MediaServiceData.instance().setMoreSubtitlesUnlocked(option.isSelected()) },
                MediaServiceData.instance().isMoreSubtitlesUnlocked()
            )
        )
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SubtitleSettingsPresenter = SubtitleSettingsPresenter(context)
    }
}
