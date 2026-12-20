package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The Search section of the settings, as cards on its own screen
 */
class SearchSectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_search)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { SearchSettingsPresenter.instance(context!!).showGeneral() },
                R.drawable.settings_general
            ).setPanel(object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    SearchSettingsPresenter.instance(context!!).appendGeneralRows(rows)
                }
            }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_voice_engine),
                Runnable { SearchSettingsPresenter.instance(context!!).showVoiceEngine() },
                R.drawable.settings_search
            ).setPanel(object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    SearchSettingsPresenter.instance(context!!).appendVoiceEngineRows(rows)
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
