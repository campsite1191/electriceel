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
 * The General card of the System settings: the cards of the general settings on their own screen (System - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
@Singleton
class SystemGeneralSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val generalSettingsPresenter: GeneralSettingsPresenter,
    private val settingsCardsPresenter: SettingsCardsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        settingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.api_keys),
                Runnable { generalSettingsPresenter.showApiKeys() },
                R.drawable.settings_api_keys
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendApiKeysRows(rows) })
                .withDescription(context.getString(R.string.card_desc_api_keys))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.category_background_playback),
                Runnable { generalSettingsPresenter.showBackgroundPlayback() },
                R.drawable.settings_background_playback
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendBackgroundPlaybackRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.child_mode),
                Runnable { generalSettingsPresenter.showChildMode() },
                R.drawable.settings_child_mode
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendChildModeRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { generalSettingsPresenter.showDisable() },
                R.drawable.settings_disable
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendDisableRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_exit_options),
                Runnable { generalSettingsPresenter.showExit() },
                R.drawable.settings_exit
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendExitRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.header_history),
                Runnable { generalSettingsPresenter.showHistory() },
                R.drawable.settings_history
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendHistoryRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { generalSettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendMiscRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.network_settings),
                Runnable { generalSettingsPresenter.showNetwork() },
                R.drawable.settings_network
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendNetworkRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_remember_options),
                Runnable { generalSettingsPresenter.showRemember() },
                R.drawable.settings_remember
            ).withPanel(settingsPanel { rows -> generalSettingsPresenter.appendRememberRows(rows) }).markRebuildable()
        )

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
