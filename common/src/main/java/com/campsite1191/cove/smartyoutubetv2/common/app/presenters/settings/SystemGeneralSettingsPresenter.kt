package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The General card of the System settings: the cards of the general settings on their own screen (System - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
class SystemGeneralSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.api_keys),
                Runnable { GeneralSettingsPresenter.instance(context!!).showApiKeys() },
                R.drawable.settings_api_keys
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendApiKeysRows(rows) })
                .setDescription(context.getString(R.string.card_desc_api_keys))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.category_background_playback),
                Runnable { GeneralSettingsPresenter.instance(context!!).showBackgroundPlayback() },
                R.drawable.settings_background_playback
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendBackgroundPlaybackRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.child_mode),
                Runnable { GeneralSettingsPresenter.instance(context!!).showChildMode() },
                R.drawable.settings_child_mode
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendChildModeRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { GeneralSettingsPresenter.instance(context!!).showDisable() },
                R.drawable.settings_disable
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendDisableRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_exit_options),
                Runnable { GeneralSettingsPresenter.instance(context!!).showExit() },
                R.drawable.settings_exit
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendExitRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.header_history),
                Runnable { GeneralSettingsPresenter.instance(context!!).showHistory() },
                R.drawable.settings_history
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendHistoryRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { GeneralSettingsPresenter.instance(context!!).showMisc() },
                R.drawable.settings_misc
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendMiscRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.network_settings),
                Runnable { GeneralSettingsPresenter.instance(context!!).showNetwork() },
                R.drawable.settings_network
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendNetworkRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_remember_options),
                Runnable { GeneralSettingsPresenter.instance(context!!).showRemember() },
                R.drawable.settings_remember
            ).setPanel(settingsPanel { rows -> GeneralSettingsPresenter.instance(context!!).appendRememberRows(rows) }).setRebuildable()
        )

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SystemGeneralSettingsPresenter = SystemGeneralSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
