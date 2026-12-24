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
 * The Search section of the settings, as cards on its own screen
 */
@Singleton
class SearchSectionSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mSettingsCardsPresenter: SettingsCardsPresenter,
    private val mSearchSettingsPresenter: SearchSettingsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_search)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        mSearchSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { mSearchSettingsPresenter.showGeneral() },
                R.drawable.settings_general
            ).withPanel(object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    mSearchSettingsPresenter.appendGeneralRows(rows)
                }
            }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_voice_engine),
                Runnable { mSearchSettingsPresenter.showVoiceEngine() },
                R.drawable.settings_search
            ).withPanel(object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    mSearchSettingsPresenter.appendVoiceEngineRows(rows)
                }
            })
        )

        return items
    }
}
