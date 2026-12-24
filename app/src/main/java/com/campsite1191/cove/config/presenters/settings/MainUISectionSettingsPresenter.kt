package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The User interface section of the settings, as cards on its own screen. General is a screen of cards too: the user interface settings panel,
 * broken up.
 */
@Singleton
class MainUISectionSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mMainUISettingsPresenter: MainUISettingsPresenter,
    private val mDeArrowSettingsPresenter: DeArrowSettingsPresenter,
    private val mGeneralSettingsPresenter: MainUIGeneralSettingsPresenter,
    private val mSettingsCardsPresenter: SettingsCardsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_main_ui)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        mMainUISettingsPresenter.context = context
        mDeArrowSettingsPresenter.context = context
        mGeneralSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { mGeneralSettingsPresenter.show() },
                R.drawable.settings_general
            ).withCards(mGeneralSettingsPresenter)
        )
        // Was Color scheme options, in General
        items.add(
            SettingsItem(
                context.getString(R.string.color_scheme),
                Runnable { mMainUISettingsPresenter.showColors() },
                R.drawable.settings_color_scheme
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendColorsRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.dearrow_provider),
                Runnable { mDeArrowSettingsPresenter.show() },
                R.drawable.settings_dearrow
            ).withPanel(settingsPanel { rows -> mDeArrowSettingsPresenter.appendRows(rows) })
                .withDescription(context.getString(R.string.card_desc_dearrow)).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.header_home),
                Runnable { mMainUISettingsPresenter.showHome() },
                R.drawable.settings_home_rows
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendHomeRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.sidebar),
                Runnable { mMainUISettingsPresenter.showSidebar() },
                R.drawable.settings_sections
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendSidebarRows(rows) }).markRebuildable()
        )

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
