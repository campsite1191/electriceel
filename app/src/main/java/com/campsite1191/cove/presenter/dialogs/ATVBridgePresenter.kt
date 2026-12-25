package com.campsite1191.cove.presenter.dialogs

import android.content.Context
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ATVBridgePresenter @Inject constructor(@ApplicationContext context: Context) : BridgePresenter(context) {
    override val packageName: String get() = ATV_YOUTUBE_PKG_NAME

    override val packageUrl: String get() = ATV_BRIDGE_PKG_URL

    override val packageSignatureHash: Array<Int> get() = ATV_YOUTUBE_PKG_HASH

    override fun checkLauncher(): Boolean = Helpers.isAndroidTVLauncher(context)

    companion object {
        private val ATV_YOUTUBE_PKG_HASH: Array<Int> = arrayOf(-1) // always reinstall
        private const val ATV_YOUTUBE_PKG_NAME = "com.google.android.youtube.tv"
        private const val ATV_BRIDGE_PKG_URL =
            "https://github.com/yuliskov/SmartTubeNext/releases/download/latest/ATV_SYTV_Bridge.apk"
    }
}
