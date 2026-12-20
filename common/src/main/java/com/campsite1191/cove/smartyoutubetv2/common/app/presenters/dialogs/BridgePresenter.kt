package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.util.Log
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.utils.LoadingManager
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

abstract class BridgePresenter(context: Context) : BasePresenter<Void>(context), MotherActivity.OnResult {
    private val generalData = GeneralData.instance(context)
    private var removeOldApkFirst = false
    private var bridgePath: String? = null
    private var forceInstall = false

    fun start() {
        if (!generalData.isBridgeCheckEnabled()) {
            onFinish()
            return
        }

        runBridgeInstaller(false)
    }

    private fun startDialog() {
        val context = requireContext()
        val settingsPresenter = AppDialogPresenter.instance(context)

        val updateCheckOption = UiOptionItem.from(
            context.getString(R.string.enable_voice_search)
        ) { installBridgeIfNeeded() }

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context.getString(R.string.show_again),
                { optionItem -> generalData.setBridgeCheckEnabled(optionItem.isSelected()) },
                generalData.isBridgeCheckEnabled()
            )
        )
        settingsPresenter.appendSingleButton(updateCheckOption)

        //settingsPresenter.setOnFinish(getOnFinish());
        settingsPresenter.showDialog(context.getString(R.string.enable_voice_search))
    }

    fun runBridgeInstaller(force: Boolean) {
        forceInstall = force

        if (!checkLauncher()) {
            onFinish()
            return
        }

        if (forceInstall) {
            LoadingManager.showLoading(context, true)
        }

        // Original tube installed
        removeOldApkFirst = isOldApkInstalled()
        // Download apk first and start dialog when download complete
        downloadPackageFromUrl(requireContext(), getPackageUrl())
    }

    private fun isOldApkInstalled(): Boolean {
        val info = getPackageSignature(getPackageName()) ?: return false
        val signatures = info.signatures ?: return false

        return getPackageSignatureHash().none { it == signatures[0].hashCode() }
    }

    private fun getPackageSignature(pkgName: String): PackageInfo? {
        val manager = requireContext().packageManager
        var packageInfo: PackageInfo? = null

        try {
            packageInfo = manager.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
        } catch (e: NameNotFoundException) {
            e.printStackTrace()
        }

        return packageInfo
    }

    private fun downloadPackageFromUrl(context: Context, pkgUrl: String) {
        Log.d(TAG, "Installing bridge apk")

        Thread {
            val apk = File(context.cacheDir, "bridge.apk")

            try {
                val connection = URL(pkgUrl).openConnection() as HttpURLConnection
                connection.connect()

                connection.inputStream.use { input ->
                    FileOutputStream(apk).use { out ->
                        val buffer = ByteArray(8 * 1024)
                        var read = input.read(buffer)

                        while (read != -1) {
                            out.write(buffer, 0, read)
                            read = input.read(buffer)
                        }
                    }
                }

                Helpers.postOnUiThread { onDownloadCompleted(apk.absolutePath) }
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun onDownloadCompleted(path: String) {
        bridgePath = path

        val bridgePath = bridgePath
        if (bridgePath != null) {
            if (forceInstall) {
                installBridgeIfNeeded()
            } else {
                startDialog()
            }
        }
    }

    private fun installBridgeFromPath(context: Context) {
        Helpers.installPackage(context, bridgePath)
    }

    override fun onResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == Helpers.REMOVE_PACKAGE_CODE && !isOldApkInstalled()) {
            installBridgeFromPath(requireContext())
        } else {
            MessageHelpers.showMessage(context, "The package " + getPackageName() + " cannot be uninstalled!")
        }
    }

    private fun installBridgeIfNeeded() {
        LoadingManager.showLoading(context, false)

        if (removeOldApkFirst) {
            val context = context
            if (context is MotherActivity) {
                context.addOnResult(this)

                Helpers.removePackageAndGetResult(context as Activity, getPackageName())
            }
        } else {
            installBridgeFromPath(requireContext())
        }
    }

    protected abstract fun getPackageName(): String
    protected abstract fun getPackageUrl(): String
    protected abstract fun getPackageSignatureHash(): Array<Int>
    protected abstract fun checkLauncher(): Boolean

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    private companion object {
        const val TAG = "BridgePresenter"
    }
}
