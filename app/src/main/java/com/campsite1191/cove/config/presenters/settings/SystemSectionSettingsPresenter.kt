package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The System section of the settings (was General), as cards on its own screen. General is a screen of cards too: the general settings panel,
 * broken up.
 */
@Singleton
class SystemSectionSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mSettingsCardsPresenter: SettingsCardsPresenter,
    private val mGeneralSettingsPresenter: SystemGeneralSettingsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_system)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { mGeneralSettingsPresenter.show() },
                R.drawable.settings_general
            ).withCards(mGeneralSettingsPresenter)
        )

        return items
    }
}
