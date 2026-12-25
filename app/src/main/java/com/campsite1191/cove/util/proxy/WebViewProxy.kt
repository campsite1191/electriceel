package com.campsite1191.cove.util.proxy

import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.campsite1191.cove.config.prefs.ProxyType

/**
 * The proxy of the app's WebViews (sign-in's browser, the poToken generators): the one in the settings, or none. androidx.webkit's
 * ProxyController is process wide, so it's set once here for every WebView.
 */
internal object WebViewProxy {
    private const val TAG = "WebViewProxy"

    // Whether this process set an override: a new process has none, so nothing is cleared when the proxy is off from the start
    private var isOverrideSet = false

    /**
     * Sets the proxy in the settings, or clears it when it's off or has no server: the WebViews then follow the system's, as before.
     */
    fun apply(context: Context) {
        val appContext = context.applicationContext
        if (Looper.myLooper() != Looper.getMainLooper()) {
            ContextCompat.getMainExecutor(appContext).execute { applyOnMain(appContext) }
            return
        }

        applyOnMain(appContext)
    }

    private fun applyOnMain(context: Context) {
        val config = ProxySettings.config

        // Nothing to set, and none was: the WebView isn't touched
        if (!config.isUsable && !isOverrideSet) {
            return
        }

        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            Log.w(TAG, "This WebView can't have its proxy set")
            return
        }

        try {
            val controller = ProxyController.getInstance()
            // The callbacks of ProxyController run on the UI thread
            val mainExecutor = ContextCompat.getMainExecutor(context)

            if (!config.isUsable) {
                controller.clearProxyOverride(mainExecutor) {}
                isOverrideSet = false
                return
            }

            val scheme = if (config.type == ProxyType.SOCKS5) "socks5" else "http"
            val webConfig = ProxyConfig.Builder()
                .addProxyRule("$scheme://${config.host}:${config.port}")
                .build()

            controller.setProxyOverride(webConfig, mainExecutor) {}
            isOverrideSet = true
        } catch (e: RuntimeException) {
            // e.g. a WebView provider that's missing, or a rule it refuses
            Log.e(TAG, "Can't set the WebView proxy: " + e.message)
        }
    }
}
