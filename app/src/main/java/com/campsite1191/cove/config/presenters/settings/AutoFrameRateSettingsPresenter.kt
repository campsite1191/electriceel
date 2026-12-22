package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.controllers.AutoFrameRateController
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AutoFrameRateSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mPlayerData: PlayerData,
) : BasePresenter<Void>(context) {

    fun show() {
        show {}
    }

    fun show(onFinish: Runnable) {
        AppDialogEntryPoint.from(context!!).showPanel(
            context!!.getString(R.string.auto_frame_rate),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@AutoFrameRateSettingsPresenter.appendRows(rows)
                }
            },
            onFinish
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(settingsPresenter: SettingsRows) {
        appendAutoFrameRateCategory(settingsPresenter)
        appendAutoFrameRatePauseCategory(settingsPresenter)
        settingsPresenter.appendCategory(AutoFrameRateController.createAutoFrameRateKeepModeCategory(context!!, mPlayerData))
        settingsPresenter.appendCategory(AutoFrameRateController.createAutoFrameRateSkipFrameRatesCategory(context!!, mPlayerData))
        settingsPresenter.appendCategory(AutoFrameRateController.createAutoFrameRateSkipRefreshRatesCategory(context!!, mPlayerData))
        appendAutoFrameRateModesCategory(settingsPresenter)
    }

    private fun appendAutoFrameRateCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AutoFrameRateController.createAutoFrameRateCategory(context!!, mPlayerData)
        settingsPresenter.appendCategory(category)
    }

    private fun appendAutoFrameRatePauseCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AutoFrameRateController.createAutoFrameRatePauseCategory(context!!, mPlayerData)
        settingsPresenter.appendCategory(category)
    }

    private fun appendAutoFrameRateModesCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AutoFrameRateController.createAutoFrameRateModesCategory(context!!)
        settingsPresenter.appendCategory(category)
    }
}
