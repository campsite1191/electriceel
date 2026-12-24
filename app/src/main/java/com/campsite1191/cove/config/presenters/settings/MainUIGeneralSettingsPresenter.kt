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
 * The General card of the User interface settings: the cards of the user interface settings on their own screen (User interface - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
@Singleton
class MainUIGeneralSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mMainUISettingsPresenter: MainUISettingsPresenter,
    private val mSettingsCardsPresenter: SettingsCardsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        mMainUISettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.context_menu),
                Runnable { mMainUISettingsPresenter.showContextMenuItems() },
                R.drawable.settings_context_menu
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendContextMenuItemsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_buttons_options),
                Runnable { mMainUISettingsPresenter.showButtons() },
                R.drawable.settings_top_buttons
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_cards_options),
                Runnable { mMainUISettingsPresenter.showCards() },
                R.drawable.settings_cards
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendCardsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { mMainUISettingsPresenter.showTime() },
                R.drawable.settings_time
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_channels_options),
                Runnable { mMainUISettingsPresenter.showChannels() },
                R.drawable.settings_channels
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendChannelsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_sort_options),
                Runnable { mMainUISettingsPresenter.showSorting() },
                R.drawable.settings_sort
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendSortingRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { mMainUISettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_scale_options),
                Runnable { mMainUISettingsPresenter.showScale() },
                R.drawable.settings_ui_scale
            ).withPanel(settingsPanel { rows -> mMainUISettingsPresenter.appendScaleRows(rows) })
        )

        // Each card only builds its panel: shown again unseen when settings change under it (see SettingsItem.setRebuildable)
        for (item in items) {
            item.markRebuildable()
        }

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
