package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.service.SidebarService
import com.campsite1191.cove.manager.OldVideoFilter
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.config.prefs.OldVideosData
import com.campsite1191.cove.config.prefs.SectionFilterData

/**
 * The Hide videos older than menu of the Hide content setting
 */
class OldVideosSettingsPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val mSidebarService: SidebarService = getSidebarService()

    /**
     * The periods are radio buttons. Pressing the checked one turns the filter off and keeps the period for the quick toggle.
     */
    fun show() {
        AppDialogEntryPoint.from(context).showPanel(
            context!!.getString(R.string.hide_old_videos),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@OldVideosSettingsPresenter.appendRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(presenter: SettingsRows) {
        val data: OldVideosData = OldVideosDataEntryPoint.from(context!!)

        val periods = mutableListOf<OptionItem>()

        for (months in OldVideosData.PERIODS_MONTHS) {
            periods.add(
                UiOptionItem.from(
                    OldVideoFilter.getPeriodTitle(context!!, months),
                    { option ->
                        if (option.isSelected()) {
                            data.setPeriodMonths(months)
                            data.setEnabled(true)
                        } else if (data.getPeriodMonths() == months) {
                            // Unchecked, or another period is being checked (it turns the filter back on)
                            data.setEnabled(false)
                        }
                    },
                    data.isEnabled() && data.getPeriodMonths() == months
                )
            )
        }

        for (period in periods) {
            val others = periods.toMutableList()
            others.remove(period)
            period.setRadio(*others.toTypedArray())
        }

        val options = mutableListOf<OptionItem>()

        val quickToggle: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.quick_toggle),
            { option -> data.setQuickToggleEnabled(option.isSelected()) },
            data.isQuickToggleEnabled()
        )
        quickToggle.setToggle(true)
        options.add(quickToggle)

        val sections: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.hide_old_videos_sections)
        ) { showOldVideosSectionsMenu() }
        sections.setMenu(true)
        options.add(sections)

        options.addAll(periods)

        val title = context!!.getString(R.string.hide_old_videos)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * The sidebar sections, with the subscription groups after Subscriptions: their sections and their rows of Home as one
     * (see SectionFilterData.SECTION_CHANNEL_GROUPS)
     */
    private fun showOldVideosSectionsMenu() {
        val presenter: AppDialogPresenter = AppDialogEntryPoint.from(context)
        val data: OldVideosData = OldVideosDataEntryPoint.from(context!!)

        val options = mutableListOf<OptionItem>()

        for (section in mSidebarService.getDefaultSections().entries) {
            val sectionId = section.value

            if (OldVideoFilter.isSupportedSection(sectionId)) {
                options.add(createSectionItem(data, section.key, sectionId))
            }

            if (sectionId == MediaGroup.TYPE_SUBSCRIPTIONS) {
                options.add(createSectionItem(data, R.string.subscription_groups, SectionFilterData.SECTION_CHANNEL_GROUPS))
            }
        }

        val title = context!!.getString(R.string.hide_old_videos_sections)
        presenter.appendCheckedCategory(title, options)
        presenter.showDialog(title)
    }

    private fun createSectionItem(data: OldVideosData, titleResId: Int, sectionId: Int): OptionItem =
        UiOptionItem.from(
            context!!.getString(titleResId),
            { option -> data.setSectionEnabled(sectionId, option.isSelected()) },
            data.isSectionEnabled(sectionId)
        )

    companion object {
        @JvmStatic
        fun instance(context: Context): OldVideosSettingsPresenter = OldVideosSettingsPresenter(context)
    }
}
