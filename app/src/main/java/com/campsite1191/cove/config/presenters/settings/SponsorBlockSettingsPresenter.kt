package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.SponsorBlockData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.controllers.SponsorBlockController.SegmentAction
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.Utils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SponsorBlockSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val sponsorBlockData: SponsorBlockData
) : BasePresenter<Void>(context) {

    fun show(onFinish: Runnable?) {
        AppDialogEntryPoint.from(context).showPanel(
            requireNotNull(context).getString(R.string.content_block_provider),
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

        val actions: Set<SegmentAction> = sponsorBlockData.actions

        for (action in actions) {
            // Opens its list of actions
            options.add(
                UiOptionItem.menu(
                    UiOptionItem.from(
                        getColoredString(
                            sponsorBlockData.getLocalizedRes(action.segmentCategory),
                            sponsorBlockData.getColorRes(action.segmentCategory)
                        )
                    ) { _ ->
                        val dialogPresenter: AppDialogPresenter = AppDialogEntryPoint.from(context)

                        val nestedOptions = mutableListOf<OptionItem>()
                        nestedOptions.add(
                            UiOptionItem.from(
                                requireNotNull(context).getString(R.string.content_block_action_none),
                                { _ -> sponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_DO_NOTHING) },
                                action.actionType == SponsorBlockData.ACTION_DO_NOTHING
                            )
                        )
                        nestedOptions.add(
                            UiOptionItem.from(
                                requireNotNull(context).getString(R.string.content_block_action_only_skip),
                                { _ -> sponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_SKIP_ONLY) },
                                action.actionType == SponsorBlockData.ACTION_SKIP_ONLY
                            )
                        )
                        nestedOptions.add(
                            UiOptionItem.from(
                                requireNotNull(context).getString(R.string.content_block_action_toast),
                                { _ -> sponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_SKIP_WITH_TOAST) },
                                action.actionType == SponsorBlockData.ACTION_SKIP_WITH_TOAST
                            )
                        )
                        nestedOptions.add(
                            UiOptionItem.from(
                                requireNotNull(context).getString(R.string.content_block_action_dialog),
                                { _ -> sponsorBlockData.setAction(action.segmentCategory, SponsorBlockData.ACTION_SHOW_DIALOG) },
                                action.actionType == SponsorBlockData.ACTION_SHOW_DIALOG
                            )
                        )

                        val title = requireNotNull(context).getString(sponsorBlockData.getLocalizedRes(action.segmentCategory))

                        dialogPresenter.appendRadioCategory(title, nestedOptions)
                        dialogPresenter.showDialog(title)
                    }
                )
            )
        }

        settingsPresenter.appendStringsCategory(requireNotNull(context).getString(R.string.content_block_action_type), options)
    }

    private fun appendColorMarkersCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (segmentCategory in sponsorBlockData.allCategories) {
            options.add(
                UiOptionItem.from(
                    getColoredString(
                        sponsorBlockData.getLocalizedRes(segmentCategory),
                        sponsorBlockData.getColorRes(segmentCategory)
                    ),
                    { optionItem ->
                        if (optionItem.isSelected()) {
                            sponsorBlockData.enableColorMarker(segmentCategory)
                        } else {
                            sponsorBlockData.disableColorMarker(segmentCategory)
                        }
                    },
                    sponsorBlockData.isColorMarkerEnabled(segmentCategory)
                )
            )
        }

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.sponsor_color_markers), options)
    }

    private fun appendIgnoreShortSegmentsCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AppDialogUtil.createIgnoreShortSegmentsCategory(requireNotNull(context))
        settingsPresenter.appendCategory(category)
    }

    private fun appendLinks(settingsPresenter: SettingsRows) {
        val statsCheckOption: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.content_block_status)
        ) { Utils.openLink(context, requireNotNull(context).getString(R.string.content_block_status_url)) }

        val webSiteOption: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.about_sponsorblock)
        ) { Utils.openLink(context, requireNotNull(context).getString(R.string.content_block_provider_url)) }

        settingsPresenter.appendSingleButton(statsCheckOption)
        settingsPresenter.appendSingleButton(webSiteOption)
    }

    private fun appendMiscCategory(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.paid_content_notification),
                { optionItem -> sponsorBlockData.applyPaidContentNotificationEnabled(optionItem.isSelected()) },
                sponsorBlockData.isPaidContentNotificationEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.skip_each_segment_once),
                { optionItem -> sponsorBlockData.applyDontSkipSegmentAgainEnabled(optionItem.isSelected()) },
                sponsorBlockData.isDontSkipSegmentAgainEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.content_block_alt_server),
                requireNotNull(context).getString(R.string.content_block_alt_server_desc),
                { optionItem -> sponsorBlockData.enableAltServer(optionItem.isSelected()) },
                sponsorBlockData.isAltServerEnabled()
            )
        )

        settingsPresenter.appendToggleCategory(requireNotNull(context).getString(R.string.player_other), options)
    }

    private fun getColoredString(strResId: Int, colorResId: Int): CharSequence {
        val origin = requireNotNull(context).getString(strResId)
        val colorMark = Utils.color("●", ContextCompat.getColor(requireNotNull(context), colorResId))
        return TextUtils.concat(colorMark, " ", origin)
    }
}
