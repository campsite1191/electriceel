package com.campsite1191.cove.media.sabr

/**
 * Whether the device has a network that reaches the internet, as the app knows it (the library has no Context). With none, a
 * request that can't connect says nothing about its host: no other host is tried and none is marked failed, or one Wi-Fi drop
 * would keep the player off its media network for half an hour (see GoogleVideoHosts#markNetworkFailed).
 */
internal object ValidatedNetwork {
    @Volatile
    private var networkAvailabilitySupplier: (() -> Boolean)? = null

    fun updateSupplier(supplier: (() -> Boolean)?) {
        networkAvailabilitySupplier = supplier
    }

    /**
     * True when the app didn't say (e.g. in tests): today's behaviour
     */
    fun isAvailable(): Boolean {
        val supplier = networkAvailabilitySupplier

        return supplier == null || supplier()
    }
}
