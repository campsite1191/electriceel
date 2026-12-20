package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The General card of the User interface settings: the cards of the user interface settings on their own screen (User interface - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
class MainUIGeneralSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.context_menu),
                Runnable { MainUISettingsPresenter.instance(context!!).showContextMenuItems() },
                R.drawable.settings_context_menu
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendContextMenuItemsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_buttons_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showButtons() },
                R.drawable.settings_top_buttons
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_cards_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showCards() },
                R.drawable.settings_cards
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendCardsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showTime() },
                R.drawable.settings_time
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_channels_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showChannels() },
                R.drawable.settings_channels
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendChannelsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_sort_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showSorting() },
                R.drawable.settings_sort
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendSortingRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showMisc() },
                R.drawable.settings_misc
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_scale_options),
                Runnable { MainUISettingsPresenter.instance(context!!).showScale() },
                R.drawable.settings_ui_scale
            ).setPanel(settingsPanel { rows -> MainUISettingsPresenter.instance(context!!).appendScaleRows(rows) })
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
