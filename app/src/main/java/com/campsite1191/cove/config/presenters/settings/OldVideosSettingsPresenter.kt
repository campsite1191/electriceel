package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.OldVideosData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.manager.OldVideoFilter
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.service.SidebarService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Hide videos older than menu of the Hide content setting
 */
@Singleton
class OldVideosSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    override val sidebarService: SidebarService,
    private val appDialogPresenter: AppDialogPresenter,
    private val oldVideosData: OldVideosData
) : BasePresenter<Void>(context) {

    /**
     * The periods are radio buttons. Pressing the checked one turns the filter off and keeps the period for the quick toggle.
     */
    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.hide_old_videos),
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
        val data: OldVideosData = oldVideosData

        val periods = mutableListOf<OptionItem>()

        for (months in OldVideosData.PERIODS_MONTHS) {
            periods.add(
                UiOptionItem.from(
                    OldVideoFilter.getPeriodTitle(requireNotNull(context), months),
                    { option ->
                        if (option.isSelected()) {
                            data.applyPeriodMonths(months)
                            data.applyEnabled(true)
                        } else if (data.periodMonths == months) {
                            // Unchecked, or another period is being checked (it turns the filter back on)
                            data.applyEnabled(false)
                        }
                    },
                    data.isEnabled() && data.periodMonths == months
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
            requireNotNull(context).getString(R.string.quick_toggle),
            { option -> data.applyQuickToggleEnabled(option.isSelected()) },
            data.isQuickToggleEnabled()
        )
        quickToggle.updateToggle(true)
        options.add(quickToggle)

        val sections: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.hide_old_videos_sections)
        ) { showOldVideosSectionsMenu() }
        sections.updateMenu(true)
        options.add(sections)

        options.addAll(periods)

        val title = requireNotNull(context).getString(R.string.hide_old_videos)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * The sidebar sections, with the subscription groups after Subscriptions: their sections and their rows of Home as one
     * (see SectionFilterData.SECTION_CHANNEL_GROUPS)
     */
    private fun showOldVideosSectionsMenu() {
        // The caller's context localizes the dialog it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        val presenter: AppDialogPresenter = appDialogPresenter
        val data: OldVideosData = oldVideosData

        val options = mutableListOf<OptionItem>()

        for (section in sidebarService.defaultSectionsValue.entries) {
            val sectionId = section.value

            if (OldVideoFilter.isSupportedSection(sectionId)) {
                options.add(createSectionItem(data, section.key, sectionId))
            }

            if (sectionId == MediaGroup.TYPE_SUBSCRIPTIONS) {
                options.add(createSectionItem(data, R.string.subscription_groups, SectionFilterData.SECTION_CHANNEL_GROUPS))
            }
        }

        val title = requireNotNull(context).getString(R.string.hide_old_videos_sections)
        presenter.appendCheckedCategory(title, options)
        presenter.showDialog(title)
    }

    private fun createSectionItem(data: OldVideosData, titleResId: Int, sectionId: Int): OptionItem = UiOptionItem.from(
        requireNotNull(context).getString(titleResId),
        { option -> data.setSectionEnabled(sectionId, option.isSelected()) },
        data.isSectionEnabled(sectionId)
    )
}
