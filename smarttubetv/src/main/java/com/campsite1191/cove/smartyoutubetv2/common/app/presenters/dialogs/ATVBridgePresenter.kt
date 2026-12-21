package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers

class ATVBridgePresenter(context: Context) : BridgePresenter(context) {
    fun unhold() {
        instance = null
    }

    override fun getPackageName(): String = ATV_YOUTUBE_PKG_NAME

    override fun getPackageUrl(): String = ATV_BRIDGE_PKG_URL

    override fun getPackageSignatureHash(): Array<Int> = ATV_YOUTUBE_PKG_HASH

    override fun checkLauncher(): Boolean = Helpers.isAndroidTVLauncher(context)

    companion object {
        private val ATV_YOUTUBE_PKG_HASH: Array<Int> = arrayOf(-1) // always reinstall
        private const val ATV_YOUTUBE_PKG_NAME = "com.google.android.youtube.tv"
        private const val ATV_BRIDGE_PKG_URL =
            "https://github.com/yuliskov/SmartTubeNext/releases/download/latest/ATV_SYTV_Bridge.apk"

        private var instance: ATVBridgePresenter? = null

        @JvmStatic
        fun instance(context: Context): ATVBridgePresenter {
            val current = instance ?: ATVBridgePresenter(context).also { instance = it }

            current.context = context

            return current
        }
    }
}
