package com.campsite1191.cove.util.proxy

import android.content.Context
import com.campsite1191.cove.config.prefs.ProxyConfig
import com.campsite1191.cove.config.prefs.common.DataChangeBase
import com.campsite1191.cove.di.NetworkDataEntryPoint
import com.campsite1191.cove.util.okhttp.OkHttpManager
import com.campsite1191.cove.util.okhttp.ProxyAuthenticator

/**
 * The proxy in use, as the settings have it: read once at start and again each time they change. The OkHttp stack
 * (OkHttpCommons), the WebViews (WebViewProxy) and the player (PlayerMediaSourceFactory) read it.
 */
internal object ProxySettings {
    /**
     * The settings of the time, [ProxyConfig.NONE] before [init] and when the proxy is off.
     */
    @Volatile
    var config: ProxyConfig = ProxyConfig.NONE
        private set

    // Held here: NetworkData keeps its listeners weakly
    private var onChange: DataChangeBase.OnDataChange? = null

    /**
     * Applies the saved settings and listens to their changes: once per process, from the app's start.
     */
    fun init(context: Context) {
        if (onChange != null) {
            return
        }

        val appContext = context.applicationContext
        update(appContext)

        onChange = DataChangeBase.OnDataChange { update(appContext) }
            .also { NetworkDataEntryPoint.from(appContext).registerOnChange(it) }

        // The SOCKS5 login goes through the JDK's authenticator
        ProxyAuthenticator.installSocks5Authenticator()
    }

    private fun update(context: Context) {
        config = NetworkDataEntryPoint.from(context).proxyConfig
        WebViewProxy.apply(context)
        // The clients already made keep their proxy: the next ones are made with this
        OkHttpManager.unhold()
    }
}
