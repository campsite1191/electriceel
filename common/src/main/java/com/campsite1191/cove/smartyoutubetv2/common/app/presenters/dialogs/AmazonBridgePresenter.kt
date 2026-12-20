package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers

class AmazonBridgePresenter(context: Context) : BridgePresenter(context) {
    fun unhold() {
        instance = null
    }

    override fun getPackageName(): String = AMAZON_YOUTUBE_PKG_NAME

    override fun getPackageUrl(): String = AMAZON_BRIDGE_PKG_URL

    override fun getPackageSignatureHash(): Array<Int> = AMAZON_YOUTUBE_PKG_HASH

    override fun checkLauncher(): Boolean = Helpers.isAmazonFireTVDevice()

    companion object {
        private val AMAZON_YOUTUBE_PKG_HASH: Array<Int> = arrayOf(-1) // always reinstall
        private const val AMAZON_YOUTUBE_PKG_NAME = "com.amazon.firetv.youtube"
        private const val AMAZON_BRIDGE_PKG_URL =
            "https://github.com/yuliskov/SmartTubeNext/releases/download/latest/Amazon_SYTV_Bridge.apk"

        private var instance: AmazonBridgePresenter? = null

        @JvmStatic
        fun instance(context: Context): AmazonBridgePresenter {
            val current = instance ?: AmazonBridgePresenter(context).also { instance = it }

            current.context = context

            return current
        }
    }
}
