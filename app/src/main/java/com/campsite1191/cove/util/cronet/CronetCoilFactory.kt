package com.campsite1191.cove.util.cronet

import android.content.Context
import com.campsite1191.cove.util.okhttp.OkHttpCommons
import com.campsite1191.cove.util.okhttp.OkHttpManager
import com.campsite1191.cove.util.proxy.ProxySettings
import com.google.net.cronet.okhttptransport.CronetCallFactory
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import okhttp3.Call

private val coilFactoryLock = ReentrantLock()

@Volatile
private var cachedCronetCallFactory: Call.Factory? = null

/**
 * Returns a shared [Call.Factory] for Coil image loads: uses [CronetCallFactory] backed by
 * [CronetManager] when the native Cronet engine is available, falling back to the pure
 * [OkHttpManager.instance] client otherwise. Must be invoked lazily off the main thread.
 */
internal fun coilCallFactory(
    context: Context,
    engineProvider: (Context) -> org.chromium.net.CronetEngine? = CronetManager::getEngine,
    fallbackFactory: () -> Call.Factory = { OkHttpManager.instance.client },
    isProxyUsable: () -> Boolean = { ProxySettings.config.isUsable }
): Call.Factory {
    if (isProxyUsable()) {
        return fallbackFactory()
    }

    cachedCronetCallFactory?.let { return it }

    return coilFactoryLock.withLock {
        cachedCronetCallFactory?.let { return@withLock it }

        val engine = engineProvider(context.applicationContext)
        if (engine != null) {
            CronetCallFactory.newBuilder(engine)
                .setReadTimeoutMillis(OkHttpCommons.READ_TIMEOUT_MS.toInt())
                .build()
                .also { cachedCronetCallFactory = it }
        } else {
            fallbackFactory()
        }
    }
}

internal fun resetCoilCallFactoryForTesting() {
    coilFactoryLock.withLock {
        cachedCronetCallFactory = null
    }
}
