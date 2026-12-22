package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.ATVBridgePresenter
import com.campsite1191.cove.presenter.dialogs.AmazonBridgePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AboutSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mAppDialogPresenter: AppDialogPresenter,
    private val mATVBridgePresenter: ATVBridgePresenter,
    private val mAmazonBridgePresenter: AmazonBridgePresenter,
) : BasePresenter<Void>(context) {

    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        mAppDialogPresenter.context = context
        mAppDialogPresenter.showPanel(
            String.format(
                "%s %s",
                context!!.getString(com.campsite1191.cove.R.string.app_name),
                AppInfoHelpers.getAppVersionName(context!!)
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
            context!!.getString(R.string.install_bridge)
        ) { startBridgePresenter() }

        settingsPresenter.appendSingleButton(installBridgeOption)
    }

    private fun startBridgePresenter() {
        MessageHelpers.showLongMessage(context, R.string.enable_voice_search_desc)

        // The caller's context localizes and installs from the bridges (see BasePresenter.context)
        mATVBridgePresenter.context = context
        mATVBridgePresenter.runBridgeInstaller(true)

        mAmazonBridgePresenter.context = context
        mAmazonBridgePresenter.runBridgeInstaller(true)
    }
}
