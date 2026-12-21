package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.campsite1191.cove.smartyoutubetv2.sabr.ValidatedNetwork
import java.util.function.BooleanSupplier

/**
 * Tells the player's requests whether the device has a network that reaches the internet (see ValidatedNetwork): the active one,
 * validated by Android's check. Asked when a request fails, so no callback is kept.
 */
object ValidatedNetworkState {
    @JvmStatic
    fun install(context: Context) {
        val manager =
            context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?

        if (manager != null) {
            ValidatedNetwork.setSupplier(BooleanSupplier { isValidated(manager) })
        }
    }

    private fun isValidated(manager: ConnectivityManager): Boolean {
        return try {
            val network = manager.activeNetwork
            val capabilities = if (network != null) manager.getNetworkCapabilities(network) else null

            capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: RuntimeException) { // e.g. a SecurityException of a vendor's build: unknown, as before
            true
        }
    }
}
