package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.di.SystemGeneralSettingsPresenterEntryPoint
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter

/**
 * The System section of the settings (was General), as cards on its own screen. General is a screen of cards too: the general settings panel,
 * broken up.
 */
class SystemSectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_system)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        val generalSettingsPresenter = SystemGeneralSettingsPresenterEntryPoint.from(context)
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { generalSettingsPresenter.show() },
                R.drawable.settings_general
            ).setCards(generalSettingsPresenter)
        )

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SystemSectionSettingsPresenter = SystemSectionSettingsPresenter(context)
    }
}
