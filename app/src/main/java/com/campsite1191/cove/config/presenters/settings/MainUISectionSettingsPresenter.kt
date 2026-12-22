package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.di.DeArrowSettingsPresenterEntryPoint
import com.campsite1191.cove.di.MainUIGeneralSettingsPresenterEntryPoint
import com.campsite1191.cove.di.MainUISettingsPresenterEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter

/**
 * The User interface section of the settings, as cards on its own screen. General is a screen of cards too: the user interface settings panel,
 * broken up.
 */
class MainUISectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_main_ui)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        val mainUISettingsPresenter = MainUISettingsPresenterEntryPoint.from(context)
        val deArrowSettingsPresenter = DeArrowSettingsPresenterEntryPoint.from(context)
        val generalSettingsPresenter = MainUIGeneralSettingsPresenterEntryPoint.from(context)
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { generalSettingsPresenter.show() },
                R.drawable.settings_general
            ).setCards(generalSettingsPresenter)
        )
        // Was Color scheme options, in General
        items.add(
            SettingsItem(
                context.getString(R.string.color_scheme),
                Runnable { mainUISettingsPresenter.showColors() },
                R.drawable.settings_color_scheme
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendColorsRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.dearrow_provider),
                Runnable { deArrowSettingsPresenter.show() },
                R.drawable.settings_dearrow
            ).setPanel(settingsPanel { rows -> deArrowSettingsPresenter.appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_dearrow)).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.header_home),
                Runnable { mainUISettingsPresenter.showHome() },
                R.drawable.settings_home_rows
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendHomeRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.sidebar),
                Runnable { mainUISettingsPresenter.showSidebar() },
                R.drawable.settings_sections
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendSidebarRows(rows) }).setRebuildable()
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
