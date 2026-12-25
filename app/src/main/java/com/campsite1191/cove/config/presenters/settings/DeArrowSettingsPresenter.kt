package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.DeArrowData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.ClickbaitRemover
import com.campsite1191.cove.util.Utils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeArrowSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    override val mainUIData: MainUIData,
    private val deArrowData: DeArrowData,
    private val appDialogPresenter: AppDialogPresenter
) : BasePresenter<Void>(context) {

    fun show(onFinish: Runnable?) {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.dearrow_provider),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@DeArrowSettingsPresenter.appendRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(settingsPresenter: SettingsRows) {
        appendSwitches(settingsPresenter)
        appendThumbQuality(settingsPresenter)
        appendLinks(settingsPresenter)
    }

    fun show() {
        show(null)
    }

    private fun appendThumbQuality(settingsPresenter: SettingsRows) {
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

        settingsPresenter.appendRadioCategory(requireNotNull(context).getString(R.string.dearrow_not_submitted_thumbs), options)
    }

    private fun appendSwitches(settingsPresenter: SettingsRows) {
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
                requireNotNull(context).getString(R.string.crowdsoursed_titles),
                { optionItem ->
                    deArrowData.isReplaceTitlesEnabled = optionItem.isSelected()
                    mainUIData.isUnlocalizedTitlesEnabled = false
                },
                deArrowData.isReplaceTitlesEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.crowdsourced_thumbnails),
                { optionItem -> deArrowData.isReplaceThumbnailsEnabled = optionItem.isSelected() },
                deArrowData.isReplaceThumbnailsEnabled
            )
        )

        for (item in options) {
            settingsPresenter.appendSingleSwitch(item)
        }
    }

    private fun appendLinks(settingsPresenter: SettingsRows) {
        val statsCheckOption: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.dearrow_status)
        ) { Utils.openLink(context, requireNotNull(context).getString(R.string.dearrow_status_url)) }

        val webSiteOption: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.about_dearrow)
        ) { Utils.openLink(context, requireNotNull(context).getString(R.string.dearrow_provider_url)) }

        settingsPresenter.appendSingleButton(statsCheckOption)
        settingsPresenter.appendSingleButton(webSiteOption)
    }

    private fun appendDeArrowSwitch(settingsPresenter: SettingsRows) {
        val title = String.format(
            "%s (%s)",
            requireNotNull(context).getString(R.string.dearrow_provider),
            requireNotNull(context).getString(R.string.dearrow_provider_url)
        )
        val sponsorBlockOption: OptionItem = UiOptionItem.from(
            title,
            { option -> deArrowData.isDeArrowEnabled = option.isSelected() },
            deArrowData.isDeArrowEnabled
        )

        settingsPresenter.appendSingleSwitch(sponsorBlockOption)
    }
}
