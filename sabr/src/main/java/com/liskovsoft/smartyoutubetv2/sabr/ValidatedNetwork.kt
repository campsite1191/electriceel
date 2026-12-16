package com.liskovsoft.smartyoutubetv2.sabr

import androidx.annotation.Nullable
import java.util.function.BooleanSupplier

/**
 * Whether the device has a network that reaches the internet, as the app knows it (the library has no Context). With none, a
 * request that can't connect says nothing about its host: no other host is tried and none is marked failed, or one Wi-Fi drop
 * would keep the player off its media network for half an hour (see GoogleVideoHosts#markNetworkFailed).
 */
object ValidatedNetwork {
    @Volatile
    private var sSupplier: BooleanSupplier? = null

    @JvmStatic
    fun setSupplier(@Nullable supplier: BooleanSupplier?) {
        sSupplier = supplier
    }

    /**
     * True when the app didn't say (e.g. in tests): today's behaviour
     */
    @JvmStatic
    fun isAvailable(): Boolean {
        val supplier = sSupplier

        return supplier == null || supplier.asBoolean
    }
}
