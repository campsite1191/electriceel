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
    private val playerData: PlayerData
) : BasePresenter<Void>(context) {

    fun show() {
        show {}
    }

    fun show(onFinish: Runnable) {
        AppDialogEntryPoint.from(requireNotNull(context)).showPanel(
            requireNotNull(context).getString(R.string.auto_frame_rate),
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
        settingsPresenter.appendCategory(AutoFrameRateController.createAutoFrameRateKeepModeCategory(requireNotNull(context), playerData))
        settingsPresenter.appendCategory(AutoFrameRateController.createAutoFrameRateSkipFrameRatesCategory(requireNotNull(context), playerData))
        settingsPresenter.appendCategory(AutoFrameRateController.createAutoFrameRateSkipRefreshRatesCategory(requireNotNull(context), playerData))
        appendAutoFrameRateModesCategory(settingsPresenter)
    }

    private fun appendAutoFrameRateCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AutoFrameRateController.createAutoFrameRateCategory(requireNotNull(context), playerData)
        settingsPresenter.appendCategory(category)
    }

    private fun appendAutoFrameRatePauseCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AutoFrameRateController.createAutoFrameRatePauseCategory(requireNotNull(context), playerData)
        settingsPresenter.appendCategory(category)
    }

    private fun appendAutoFrameRateModesCategory(settingsPresenter: SettingsRows) {
        val category: OptionCategory = AutoFrameRateController.createAutoFrameRateModesCategory(requireNotNull(context))
        settingsPresenter.appendCategory(category)
    }
}
