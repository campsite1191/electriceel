package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.AppInfoHelpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.ATVBridgePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AmazonBridgePresenter

class AboutSettingsPresenter(context: Context) : BasePresenter<Void>(context) {

    fun show() {
        AppDialogPresenter.instance(context!!).showPanel(
            String.format(
                "%s %s",
                context!!.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.app_name),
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

        val atvPresenter: ATVBridgePresenter = ATVBridgePresenter.instance(context!!)
        atvPresenter.runBridgeInstaller(true)
        atvPresenter.unhold()

        val amazonPresenter: AmazonBridgePresenter = AmazonBridgePresenter.instance(context!!)
        amazonPresenter.runBridgeInstaller(true)
        amazonPresenter.unhold()
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): AboutSettingsPresenter = AboutSettingsPresenter(context)
    }
}
