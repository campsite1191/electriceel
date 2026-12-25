package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.ATVBridgePresenter
import com.campsite1191.cove.presenter.dialogs.AmazonBridgePresenter
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AboutSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val appDialogPresenter: AppDialogPresenter,
    private val atvBridgePresenter: ATVBridgePresenter,
    private val amazonBridgePresenter: AmazonBridgePresenter
) : BasePresenter<Void>(context) {

    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        appDialogPresenter.context = context
        appDialogPresenter.showPanel(
            String.format(
                "%s %s",
                requireNotNull(context).getString(com.campsite1191.cove.R.string.app_name),
                AppInfoHelpers.getAppVersionName(requireNotNull(context))
            ),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@AboutSettingsPresenter.appendRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(settingsPresenter: SettingsRows) {
        appendInstallBridge(settingsPresenter)
    }

    private fun appendInstallBridge(settingsPresenter: SettingsRows) {
        val installBridgeOption: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.install_bridge)
        ) { startBridgePresenter() }

        settingsPresenter.appendSingleButton(installBridgeOption)
    }

    private fun startBridgePresenter() {
        MessageHelpers.showLongMessage(context, R.string.enable_voice_search_desc)

        // The caller's context localizes and installs from the bridges (see BasePresenter.context)
        atvBridgePresenter.context = context
        atvBridgePresenter.runBridgeInstaller(true)

        amazonBridgePresenter.context = context
        amazonBridgePresenter.runBridgeInstaller(true)
    }
}
