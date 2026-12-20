package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The User interface section of the settings, as cards on its own screen. General is a screen of cards too: the user interface settings panel,
 * broken up.
 */
class MainUISectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_main_ui)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { MainUIGeneralSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_general
            ).setCards(MainUIGeneralSettingsPresenter.instance(context!!))
        )
        // Was Color scheme options, in General
        items.add(
            SettingsItem(
                context.getString(R.string.color_scheme),
                Runnable { MainUISettingsPresenter.instance(context!!).showColors() },
                R.drawable.settings_color_scheme
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendColorsRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.dearrow_provider),
                Runnable { DeArrowSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_dearrow
            ).setPanel(settingsPanel { rows -> DeArrowSettingsPresenter.instance(context!!).appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_dearrow)).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.header_home),
                Runnable { MainUISettingsPresenter.instance(context!!).showHome() },
                R.drawable.settings_home_rows
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendHomeRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.sidebar),
                Runnable { MainUISettingsPresenter.instance(context!!).showSidebar() },
                R.drawable.settings_sections
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendSidebarRows(rows) }).setRebuildable()
        )

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): MainUISectionSettingsPresenter = MainUISectionSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
