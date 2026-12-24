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
    private val mGeneralSettingsPresenter: GeneralSettingsPresenter,
    private val mSettingsCardsPresenter: SettingsCardsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.api_keys),
                Runnable { mGeneralSettingsPresenter.showApiKeys() },
                R.drawable.settings_api_keys
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendApiKeysRows(rows) })
                .withDescription(context.getString(R.string.card_desc_api_keys))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.category_background_playback),
                Runnable { mGeneralSettingsPresenter.showBackgroundPlayback() },
                R.drawable.settings_background_playback
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendBackgroundPlaybackRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.child_mode),
                Runnable { mGeneralSettingsPresenter.showChildMode() },
                R.drawable.settings_child_mode
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendChildModeRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { mGeneralSettingsPresenter.showDisable() },
                R.drawable.settings_disable
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendDisableRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_exit_options),
                Runnable { mGeneralSettingsPresenter.showExit() },
                R.drawable.settings_exit
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendExitRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.header_history),
                Runnable { mGeneralSettingsPresenter.showHistory() },
                R.drawable.settings_history
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendHistoryRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { mGeneralSettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendMiscRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.network_settings),
                Runnable { mGeneralSettingsPresenter.showNetwork() },
                R.drawable.settings_network
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendNetworkRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_remember_options),
                Runnable { mGeneralSettingsPresenter.showRemember() },
                R.drawable.settings_remember
            ).withPanel(settingsPanel { rows -> mGeneralSettingsPresenter.appendRememberRows(rows) }).markRebuildable()
        )

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
