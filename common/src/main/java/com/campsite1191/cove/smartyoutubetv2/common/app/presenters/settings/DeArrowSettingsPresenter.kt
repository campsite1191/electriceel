package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.DeArrowData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ClickbaitRemover
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

class DeArrowSettingsPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val mMainUIData: MainUIData = MainUIData.instance(context)
    private val mDeArrowData: DeArrowData = DeArrowData.instance(context)

    fun show(onFinish: Runnable?) {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.dearrow_provider),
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
                    context!!.getString(pair[0]),
                    { mMainUIData.setThumbQuality(pair[1]) },
                    mMainUIData.getThumbQuality() == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.dearrow_not_submitted_thumbs), options)
    }

    private fun appendSwitches(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.card_unlocalized_titles),
                { option ->
                    mMainUIData.setUnlocalizedTitlesEnabled(option.isSelected())
                    mDeArrowData.setReplaceTitlesEnabled(false)
                },
                mMainUIData.isUnlocalizedTitlesEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.crowdsoursed_titles),
                { optionItem ->
                    mDeArrowData.setReplaceTitlesEnabled(optionItem.isSelected())
                    mMainUIData.setUnlocalizedTitlesEnabled(false)
                },
                mDeArrowData.isReplaceTitlesEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.crowdsourced_thumbnails),
                { optionItem -> mDeArrowData.setReplaceThumbnailsEnabled(optionItem.isSelected()) },
                mDeArrowData.isReplaceThumbnailsEnabled()
            )
        )

        for (item in options) {
            settingsPresenter.appendSingleSwitch(item)
        }
    }

    private fun appendLinks(settingsPresenter: SettingsRows) {
        val statsCheckOption: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.dearrow_status)
        ) { Utils.openLink(context, context!!.getString(R.string.dearrow_status_url)) }

        val webSiteOption: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.about_dearrow)
        ) { Utils.openLink(context, context!!.getString(R.string.dearrow_provider_url)) }

        settingsPresenter.appendSingleButton(statsCheckOption)
        settingsPresenter.appendSingleButton(webSiteOption)
    }

    private fun appendDeArrowSwitch(settingsPresenter: SettingsRows) {
        val title = String.format(
            "%s (%s)",
            context!!.getString(R.string.dearrow_provider),
            context!!.getString(R.string.dearrow_provider_url)
        )
        val sponsorBlockOption: OptionItem = UiOptionItem.from(
            title,
            { option -> mDeArrowData.setDeArrowEnabled(option.isSelected()) },
            mDeArrowData.isDeArrowEnabled()
        )

        settingsPresenter.appendSingleSwitch(sponsorBlockOption)
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): DeArrowSettingsPresenter = DeArrowSettingsPresenter(context)
    }
}
