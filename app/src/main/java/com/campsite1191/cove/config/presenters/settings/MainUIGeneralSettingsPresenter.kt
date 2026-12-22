package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.di.MainUISettingsPresenterEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter

/**
 * The General card of the User interface settings: the cards of the user interface settings on their own screen (User interface - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
class MainUIGeneralSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        val mainUISettingsPresenter = MainUISettingsPresenterEntryPoint.from(context)
        items.add(
            SettingsItem(
                context.getString(R.string.context_menu),
                Runnable { mainUISettingsPresenter.showContextMenuItems() },
                R.drawable.settings_context_menu
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendContextMenuItemsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_buttons_options),
                Runnable { mainUISettingsPresenter.showButtons() },
                R.drawable.settings_top_buttons
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_cards_options),
                Runnable { mainUISettingsPresenter.showCards() },
                R.drawable.settings_cards
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendCardsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { mainUISettingsPresenter.showTime() },
                R.drawable.settings_time
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_channels_options),
                Runnable { mainUISettingsPresenter.showChannels() },
                R.drawable.settings_channels
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendChannelsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_sort_options),
                Runnable { mainUISettingsPresenter.showSorting() },
                R.drawable.settings_sort
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendSortingRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { mainUISettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_scale_options),
                Runnable { mainUISettingsPresenter.showScale() },
                R.drawable.settings_ui_scale
            ).setPanel(settingsPanel { rows -> mainUISettingsPresenter.appendScaleRows(rows) })
        )

        // Each card only builds its panel: shown again unseen when settings change under it (see SettingsItem.setRebuildable)
        for (item in items) {
            item.setRebuildable()
        }

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): MainUIGeneralSettingsPresenter = MainUIGeneralSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
