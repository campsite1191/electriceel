package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.di.SearchSettingsPresenterEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter

/**
 * The Search section of the settings, as cards on its own screen
 */
class SearchSectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_search)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        val searchSettingsPresenter = SearchSettingsPresenterEntryPoint.from(context)
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { searchSettingsPresenter.showGeneral() },
                R.drawable.settings_general
            ).setPanel(object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    searchSettingsPresenter.appendGeneralRows(rows)
                }
            }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_voice_engine),
                Runnable { searchSettingsPresenter.showVoiceEngine() },
                R.drawable.settings_search
            ).setPanel(object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    searchSettingsPresenter.appendVoiceEngineRows(rows)
                }
            })
        )

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SearchSectionSettingsPresenter = SearchSectionSettingsPresenter(context)
    }
}
