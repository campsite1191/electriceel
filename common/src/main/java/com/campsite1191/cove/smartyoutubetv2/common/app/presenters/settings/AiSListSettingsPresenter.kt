package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.AiSListManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AiSListFilterData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

class AiSListSettingsPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val mFilterData: AiSListFilterData = AiSListFilterData.instance(context)

    fun show(onFinish: Runnable?) {
        // As it opens, not as its rows are made (the settings search makes them too): e.g. the download at start failed
        AiSListManager.instance(context!!).loadIfNeeded()
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.aislist_provider),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@AiSListSettingsPresenter.appendRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(settingsPresenter: SettingsRows) {
        appendListMenu(settingsPresenter, AiSListFilterData.LIST_BLOCKLIST, R.string.aislist_blocklist)
        appendListMenu(settingsPresenter, AiSListFilterData.LIST_WARNLIST, R.string.aislist_warnlist)
        appendQuickToggleSwitch(settingsPresenter)
        appendReportsMenu(settingsPresenter)
        appendStatus(settingsPresenter)
        appendLinks(settingsPresenter)
    }

    fun show() {
        show(null)
    }

    /**
     * A list's own menu: where it applies, whether it marks instead of hiding, and the marker color
     */
    private fun appendListMenu(settingsPresenter: SettingsRows, list: Int, titleResId: Int) {
        val title = context!!.getString(titleResId)
        val listMenu: OptionItem = UiOptionItem.from(title) { showListMenu(list, title) }
        // Opens a list: its rows are found by the settings search (see setPanel)
        listMenu.setMenu(true)
        listMenu.setPanel(settingsPanel { rows -> appendListMenuRows(rows, list) })
        settingsPresenter.appendSingleButton(listMenu)
    }

    /**
     * The button on the main screen that turns the hiding of both lists off and on (see QuickTogglePresenter).
     * Shown there while a list is set to hide.
     */
    private fun appendQuickToggleSwitch(settingsPresenter: SettingsRows) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.quick_toggle),
                { option ->
                    if (option.isSelected()) {
                        // Starts on: the videos are hidden as before
                        mFilterData.setQuickToggleHiding(true)
                    }

                    mFilterData.setQuickToggleEnabled(option.isSelected())
                },
                mFilterData.isQuickToggleEnabled()
            )
        )
    }

    private fun showListMenu(list: Int, title: String) {
        val dialogPresenter: AppDialogPresenter = AppDialogPresenter.instance(context)
        appendListMenuRows(dialogPresenter, list)
        dialogPresenter.showDialog(title)
    }

    /**
     * The rows of the menu showListMenu shows (see SettingsPanel)
     */
    private fun appendListMenuRows(settingsPresenter: SettingsRows, list: Int) {
        appendSectionsCategory(settingsPresenter, list)
        val markModes = appendMarkMode(settingsPresenter, list)
        appendMarkColor(settingsPresenter, list, markModes)
    }

    private fun appendSectionsCategory(settingsPresenter: SettingsRows, list: Int) {
        val options = mutableListOf<OptionItem>()

        // Everything is first. The other choices are greyed out while it's checked.
        val everything: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.aislist_everything),
            { optionItem -> mFilterData.setEverythingEnabled(list, optionItem.isSelected()) },
            mFilterData.isEverythingEnabled(list)
        )
        options.add(everything)

        for (pair in SECTIONS) {
            val section: OptionItem = UiOptionItem.from(
                getSectionTitle(pair[0], pair[1]),
                { optionItem -> mFilterData.setHideEnabled(list, pair[0], optionItem.isSelected()) },
                mFilterData.isSectionChecked(list, pair[0])
            )
            section.setDisabledBy(everything)
            options.add(section)
        }

        settingsPresenter.appendCheckedCategory(context!!.getString(R.string.aislist_sections), options)
    }

    private fun getSectionTitle(section: Int, titleResId: Int): String {
        val title = context!!.getString(titleResId)

        return if (AiSListFilterData.isMarkOnly(section)) context!!.getString(R.string.aislist_mark_only, title) else title
    }

    /**
     * @return the modes that mark videos
     */
    private fun appendMarkMode(settingsPresenter: SettingsRows, list: Int): Array<OptionItem> {
        val options = mutableListOf<OptionItem>()
        val markingModes = mutableListOf<OptionItem>()

        for (pair in MARK_MODES) {
            val description = if (pair[1] == AiSListFilterData.MARK_MODE_ALL) context!!.getString(R.string.aislist_mark_instead_of_hide_desc) else null
            val option: OptionItem = UiOptionItem.from(
                context!!.getString(pair[0]),
                description,
                { mFilterData.setMarkMode(list, pair[1]) },
                mFilterData.getMarkMode(list) == pair[1]
            )
            options.add(option)

            if (pair[1] != AiSListFilterData.MARK_MODE_OFF) {
                markingModes.add(option)
            }
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.aislist_mark_videos), options)
        return markingModes.toTypedArray()
    }

    /**
     * Greyed out while the list's marking is off
     */
    private fun appendMarkColor(settingsPresenter: SettingsRows, list: Int, markModes: Array<OptionItem>) {
        val options = mutableListOf<OptionItem>()

        for (pair in MARK_COLORS) {
            val option: OptionItem = UiOptionItem.from(
                context!!.getString(pair[0]),
                { mFilterData.setMarkColor(list, pair[1]) },
                mFilterData.getMarkColor(list) == pair[1]
            )
            option.setRequired(*markModes)
            options.add(option)
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.aislist_mark_color), options)
    }

    /**
     * How the channels reported from the context menu are sent (see AiSListReportPresenter)
     */
    private fun appendReportsMenu(settingsPresenter: SettingsRows) {
        val title = context!!.getString(R.string.aislist_reports)
        val reportsMenu: OptionItem = UiOptionItem.from(title) { showReportsMenu(title) }
        // Opens a list: its rows are found by the settings search (see setPanel)
        reportsMenu.setMenu(true)
        reportsMenu.setPanel(settingsPanel { rows -> appendReportsMenuRows(rows) })
        settingsPresenter.appendSingleButton(reportsMenu)
    }

    private fun showReportsMenu(title: String) {
        val dialogPresenter: AppDialogPresenter = AppDialogPresenter.instance(context)
        appendReportsMenuRows(dialogPresenter)
        dialogPresenter.showDialog(title)
    }

    /**
     * The rows of the menu showReportsMenu shows (see SettingsPanel)
     */
    private fun appendReportsMenuRows(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in REPORT_AS) {
            val description = if (pair[1] == AiSListFilterData.REPORT_AS_ACCOUNT_NAME)
                context!!.getString(R.string.aislist_report_as_account_name_desc) else null
            options.add(
                UiOptionItem.from(
                    context!!.getString(pair[0]),
                    description,
                    { mFilterData.setReportAs(pair[1]) },
                    mFilterData.getReportAs() == pair[1]
                )
            )
        }

        settingsPresenter.appendRadioCategory(context!!.getString(R.string.aislist_report_as), options)

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.aislist_block_on_report),
                context!!.getString(R.string.aislist_block_on_report_desc),
                { optionItem -> mFilterData.setBlockOnReportEnabled(optionItem.isSelected()) },
                mFilterData.isBlockOnReportEnabled()
            )
        )
    }

    private fun appendStatus(settingsPresenter: SettingsRows) {
        val manager: AiSListManager = AiSListManager.instance(context!!)

        val status = if (manager.getUpdatedTimeMs() > 0)
            context!!.getString(R.string.aislist_status, manager.getBlocklistSize(), manager.getWarnlistSize())
        else
            context!!.getString(R.string.aislist_status_not_loaded)

        settingsPresenter.appendSingleButton(UiOptionItem.from(status) { })
    }

    private fun appendLinks(settingsPresenter: SettingsRows) {
        val webSiteOption: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.aislist_about)
        ) { Utils.openLink(context, context!!.getString(R.string.aislist_provider_url)) }

        settingsPresenter.appendSingleButton(webSiteOption)
    }

    companion object {
        private val SECTIONS = arrayOf(
            intArrayOf(AiSListFilterData.SECTION_HOME, R.string.header_home),
            intArrayOf(AiSListFilterData.SECTION_SEARCH, R.string.title_search),
            intArrayOf(AiSListFilterData.SECTION_SUBSCRIPTIONS, R.string.header_subscriptions),
            intArrayOf(AiSListFilterData.SECTION_SUGGESTIONS, R.string.suggestions),
            intArrayOf(AiSListFilterData.SECTION_CHANNELS, R.string.header_channels),
            intArrayOf(AiSListFilterData.SECTION_HISTORY, R.string.header_history),
            intArrayOf(AiSListFilterData.SECTION_PLAYLISTS, R.string.header_playlists),
            intArrayOf(AiSListFilterData.SECTION_WATCH_LATER, R.string.aislist_watch_later),
            intArrayOf(AiSListFilterData.SECTION_CHANNEL_GROUPS, R.string.subscription_groups)
        )
        private val MARK_MODES = arrayOf(
            intArrayOf(R.string.aislist_mark_off, AiSListFilterData.MARK_MODE_OFF),
            intArrayOf(R.string.aislist_mark_in_mark_only, AiSListFilterData.MARK_MODE_MARK_ONLY_SECTIONS),
            intArrayOf(R.string.aislist_mark_instead_of_hide, AiSListFilterData.MARK_MODE_ALL)
        )
        private val REPORT_AS = arrayOf(
            intArrayOf(R.string.aislist_report_as_anonymous, AiSListFilterData.REPORT_AS_ANONYMOUS),
            intArrayOf(R.string.aislist_report_as_account_name, AiSListFilterData.REPORT_AS_ACCOUNT_NAME)
        )
        // Also the colors of the Collaborations and Watch later labels (see SectionFilterSettingsPresenter)
        @JvmField
        val MARK_COLORS = arrayOf(
            intArrayOf(R.string.aislist_mark_color_off, AiSListFilterData.MARK_COLOR_OFF),
            intArrayOf(R.string.aislist_color_red, AiSListFilterData.MARK_COLOR_RED),
            intArrayOf(R.string.aislist_color_orange, AiSListFilterData.MARK_COLOR_ORANGE),
            intArrayOf(R.string.aislist_color_yellow, AiSListFilterData.MARK_COLOR_YELLOW),
            intArrayOf(R.string.aislist_color_green, AiSListFilterData.MARK_COLOR_GREEN),
            intArrayOf(R.string.aislist_color_blue, AiSListFilterData.MARK_COLOR_BLUE),
            intArrayOf(R.string.aislist_color_purple, AiSListFilterData.MARK_COLOR_PURPLE)
        )

        @JvmStatic
        fun instance(context: Context): AiSListSettingsPresenter = AiSListSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
