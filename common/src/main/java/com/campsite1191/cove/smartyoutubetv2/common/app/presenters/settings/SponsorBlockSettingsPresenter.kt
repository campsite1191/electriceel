package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.SponsorBlockController.SegmentAction
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SponsorBlockData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

class SponsorBlockSettingsPresenter(context: Context) : BasePresenter<Void>(context) {
    private val mSponsorBlockData: SponsorBlockData = SponsorBlockData.instance(context)

    fun show(onFinish: Runnable?) {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.content_block_provider),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@SponsorBlockSettingsPresenter.appendRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(settingsPresenter: SettingsRows) {
        appendActionsCategory(settingsPresenter)
        appendColorMarkersCategory(settingsPresenter)
        appendIgnoreShortSegmentsCategory(settingsPresenter)
        appendMiscCategory(settingsPresenter)
        appendLinks(settingsPresenter)
    }

    fun show() {
        show(null)
    }

    private fun appendActionsCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        val actions: Set<SegmentAction> = mSponsorBlockData.getActions()

        for (action in actions) {
            // Opens its list of actions
            options.add(
                UiOptionItem.menu(
                    UiOptionItem.from(
                        getColoredString(
                            mSponsorBlockData.getLocalizedRes(action.segmentCategory),
                            mSponsorBlockData.getColorRes(action.segmentCategory)
                        )
                    ) { _ ->
                        val dialogPresenter: AppDialogPresenter = AppDialogPresenter.instance(context)

                        val nestedOptions = mutableListOf<OptionItem>()
                        nestedOptions.add(
                            UiOptionItem.from(
                                context!!.getString(R.string.content_block_action_none),
                                { _ -> mSponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_DO_NOTHING) },
                                action.actionType == SponsorBlockData.ACTION_DO_NOTHING
                            )
                        )
                        nestedOptions.add(
                            UiOptionItem.from(
                                context!!.getString(R.string.content_block_action_only_skip),
                                { _ -> mSponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_SKIP_ONLY) },
                                action.actionType == SponsorBlockData.ACTION_SKIP_ONLY
                            )
                        )
                        nestedOptions.add(
                            UiOptionItem.from(
                                context!!.getString(R.string.content_block_action_toast),
                                { _ -> mSponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_SKIP_WITH_TOAST) },
                                action.actionType == SponsorBlockData.ACTION_SKIP_WITH_TOAST
                            )
                        )
                        nestedOptions.add(
                            UiOptionItem.from(
                                context!!.getString(R.string.content_block_action_dialog),
                                { _ -> mSponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_SHOW_DIALOG) },
                                action.actionType == SponsorBlockData.ACTION_SHOW_DIALOG
                            )
                        )

                        val title = context!!.getString(mSponsorBlockData.getLocalizedRes(action.segmentCategory))

                        dialogPresenter.appendRadioCategory(title, nestedOptions)
                        dialogPresenter.showDialog(title)
                    }
                )
            )
        }

        settingsPresenter.appendStringsCategory(context!!.getString(R.string.content_block_action_type), options)
    }

    private fun appendColorMarkersCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (segmentCategory in mSponsorBlockData.getAllCategories()) {
            options.add(
                UiOptionItem.from(
                    getColoredString(
                        mSponsorBlockData.getLocalizedRes(segmentCategory),
                        mSponsorBlockData.getColorRes(segmentCategory)
                    ),
                    { optionItem ->
                        if (optionItem.isSelected()) {
                            mSponsorBlockData.enableColorMarker(segmentCategory)
                        } else {
                            mSponsorBlockData.disableColorMarker(segmentCategory)
                        }
                    },
                    mSponsorBlockData.isColorMarkerEnabled(segmentCategory)
                )
            )
        }

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.sponsor_color_markers), options)
    }

    private fun appendIgnoreShortSegmentsCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createIgnoreShortSegmentsCategory(context!!)
        settingsPresenter.appendCategory(category)
    }

    private fun appendLinks(settingsPresenter: SettingsRows) {
        val statsCheckOption: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.content_block_status)
        ) { Utils.openLink(context, context!!.getString(R.string.content_block_status_url)) }

        val webSiteOption: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.about_sponsorblock)
        ) { Utils.openLink(context, context!!.getString(R.string.content_block_provider_url)) }

        settingsPresenter.appendSingleButton(statsCheckOption)
        settingsPresenter.appendSingleButton(webSiteOption)
    }

    private fun appendMiscCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.paid_content_notification),
                { optionItem -> mSponsorBlockData.setPaidContentNotificationEnabled(optionItem.isSelected()) },
                mSponsorBlockData.isPaidContentNotificationEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.skip_each_segment_once),
                { optionItem -> mSponsorBlockData.setDontSkipSegmentAgainEnabled(optionItem.isSelected()) },
                mSponsorBlockData.isDontSkipSegmentAgainEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.content_block_alt_server),
                context!!.getString(R.string.content_block_alt_server_desc),
                { optionItem -> mSponsorBlockData.enableAltServer(optionItem.isSelected()) },
                mSponsorBlockData.isAltServerEnabled()
            )
        )

        settingsPresenter.appendToggleCategory(context!!.getString(R.string.player_other), options)
    }

    private fun getColoredString(strResId: Int, colorResId: Int): CharSequence {
        val origin = context!!.getString(strResId)
        val colorMark = Utils.color("●", ContextCompat.getColor(context!!, colorResId))
        return TextUtils.concat(colorMark, " ", origin)
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SponsorBlockSettingsPresenter = SponsorBlockSettingsPresenter(context)
    }
}
