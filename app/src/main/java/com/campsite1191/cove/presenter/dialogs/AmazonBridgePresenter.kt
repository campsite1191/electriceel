package com.campsite1191.cove.presenter.dialogs

import android.content.Context
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AmazonBridgePresenter @Inject constructor(@ApplicationContext context: Context) : BridgePresenter(context) {
    override val packageName: String get() = AMAZON_YOUTUBE_PKG_NAME

    override val packageUrl: String get() = AMAZON_BRIDGE_PKG_URL

    override val packageSignatureHash: Array<Int> get() = AMAZON_YOUTUBE_PKG_HASH

    override fun checkLauncher(): Boolean = Helpers.isAmazonFireTVDevice()

    companion object {
        private val AMAZON_YOUTUBE_PKG_HASH: Array<Int> = arrayOf(-1) // always reinstall
        private const val AMAZON_YOUTUBE_PKG_NAME = "com.amazon.firetv.youtube"
        private const val AMAZON_BRIDGE_PKG_URL =
            "https://github.com/yuliskov/SmartTubeNext/releases/download/latest/Amazon_SYTV_Bridge.apk"
    }
}
