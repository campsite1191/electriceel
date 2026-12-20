package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The System section of the settings (was General), as cards on its own screen. General is a screen of cards too: the general settings panel,
 * broken up.
 */
class SystemSectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_system)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { SystemGeneralSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_general
            ).setCards(SystemGeneralSettingsPresenter.instance(context!!))
        )

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SystemSectionSettingsPresenter = SystemSectionSettingsPresenter(context)
    }
}
